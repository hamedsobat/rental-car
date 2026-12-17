package com.hamedsobat.carrental.integration;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseInitializationIT {
    private static final PostgreSQLContainer DATABASE = TestDatabase.start();
    private static final List<String> DATA_TABLES = List.of("branches", "car_categories", "fleet_capacity",
            "user_accounts", "reservations", "sample_data_history", "audit_events", "outbox_events",
            "idempotency_keys", "notifications", "processed_events");

    private DriverManagerDataSource dataSource;
    private JdbcTemplate jdbc;
    private String schema;

    @BeforeEach
    void useIsolatedSchema() {
        schema = "initialization_" + UUID.randomUUID().toString().replace("-", "");
        String separator = DATABASE.getJdbcUrl().contains("?") ? "&" : "?";
        dataSource = new DriverManagerDataSource(DATABASE.getJdbcUrl() + separator + "currentSchema=" + schema,
                DATABASE.getUsername(), DATABASE.getPassword());
        jdbc = new JdbcTemplate(dataSource);
    }

    @Test
    void flywayCreatesOnlySchemaWithoutAnyCatalogOrSampleRows() {
        Flyway flyway = migrations();

        assertEquals(1, flyway.migrate().migrationsExecuted);
        assertAllDataTablesAreEmpty();
        assertEquals(List.of("B3__reservation_schema.sql"), migrationScripts());
        assertEquals("SQL_BASELINE", jdbc.queryForObject(
                "SELECT type FROM flyway_schema_history WHERE version = '3'", String.class));

        assertEquals(0, flyway.migrate().migrationsExecuted);
        assertAllDataTablesAreEmpty();
    }

    @Test
    void completeSqlInitializerRollsBackOnFailureAndCanBeRetriedWithoutDuplicates() throws IOException {
        migrations().migrate();
        jdbc.execute("""
                ALTER TABLE audit_events ADD CONSTRAINT initialization_failure
                CHECK (action <> 'SAMPLE_DATA_INITIALIZED')
                """);
        try {
            assertThrows(DataIntegrityViolationException.class, this::initializeSampleData);
            assertAllDataTablesAreEmpty();
        } finally {
            jdbc.execute("ALTER TABLE audit_events DROP CONSTRAINT initialization_failure");
        }
        initializeSampleData();
        assertRowCounts(Map.of("branches", 3, "car_categories", 3, "fleet_capacity", 9,
                "user_accounts", 2, "reservations", 6, "sample_data_history", 1));
        Map<String, String> before = dataFingerprints();

        initializeSampleData();
        assertEquals(before, dataFingerprints());
        migrations().validate();
    }

    @Test
    void existingVersionThreeDatabaseKeepsItsDataAndMigrationHistory() throws IOException {
        assertEquals(3, historicalMigrations("3").migrate().migrationsExecuted);
        initializeSampleData();
        jdbc.update("UPDATE branches SET name='Custom branch name' WHERE city='Kraków'");
        jdbc.update("UPDATE car_categories SET description='Custom description' WHERE car_type='SEDAN'");
        jdbc.update("UPDATE fleet_capacity SET capacity=7, daily_rate=199.99 WHERE car_type='SEDAN'");
        jdbc.update("UPDATE user_accounts SET name='Custom account name' WHERE id='demo-customer'");
        Map<String, String> before = dataFingerprints();
        var history = jdbc.queryForList("SELECT * FROM flyway_schema_history ORDER BY installed_rank");

        assertEquals(0, migrations().migrate().migrationsExecuted);
        migrations().validate();
        initializeSampleData();
        assertEquals(before, dataFingerprints());
        assertEquals(history, jdbc.queryForList("SELECT * FROM flyway_schema_history ORDER BY installed_rank"));
    }

    @Test
    void existingVersionTwoDatabaseUpgradesWithoutChangingCatalogReservationsOrAccounts() throws IOException {
        historicalMigrations("2").migrate();
        jdbc.update("UPDATE branches SET address='Custom address' WHERE city='Kraków'");
        jdbc.update("UPDATE fleet_capacity SET capacity=8, daily_rate=210.25 WHERE car_type='SEDAN'");
        jdbc.execute("""
                INSERT INTO demo_users
                VALUES ('existing-customer', 'existing@example.test', 'Existing customer', 'preserved-password-hash', 'CUSTOMER')
                """);
        jdbc.execute("INSERT INTO demo_seed_state(id) VALUES (1)");
        jdbc.execute("""
                INSERT INTO reservations(id,branch_id,car_type,customer_id,customer_name,starts_at,ends_at,days,daily_rate,total_price)
                VALUES (gen_random_uuid(),'11111111-1111-1111-1111-111111111111','SEDAN','existing-customer','Existing customer',
                        now()+interval '30 days',now()+interval '31 days',1,180,180)
                """);
        var before = Map.of("branches", fingerprint("branches"), "car_categories", fingerprint("car_categories"),
                "fleet_capacity", fingerprint("fleet_capacity"), "reservations", fingerprint("reservations"));
        String accountsBefore = fingerprint("demo_users");
        String initializedAt = jdbc.queryForObject("SELECT created_at::text FROM demo_seed_state", String.class);

        assertEquals(1, migrations().migrate().migrationsExecuted);
        migrations().validate();
        initializeSampleData();
        before.forEach((table, expected) -> assertEquals(expected, fingerprint(table), table));
        assertEquals(accountsBefore, fingerprint("user_accounts"));
        assertEquals(initializedAt, jdbc.queryForObject("SELECT created_at::text FROM sample_data_history", String.class));
        assertEquals(List.of("V1__reservation_schema.sql", "V2__fleet_catalog.sql",
                "V3__account_authentication_and_sql_initialization.sql"),
                migrationScripts());
    }

    @Test
    @Timeout(30)
    void simultaneousSqlInitializersCreateOnlyOneSetOfSampleData() throws Exception {
        migrations().migrate();

        ConcurrentCalls.run(2, caller -> {
            initializeSampleData();
            return null;
        });

        assertRowCounts(Map.of("reservations", 6, "user_accounts", 2, "sample_data_history", 1, "audit_events", 1));
    }

    private Flyway migrations() {
        return Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema)
                .locations("classpath:db/migration").load();
    }

    private Flyway historicalMigrations(String target) {
        return Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema)
                .locations("classpath:db/migration/history").target(target).load();
    }

    private void initializeSampleData() throws IOException {
        TestDatabase.loadSampleData(jdbc);
    }

    private void assertAllDataTablesAreEmpty() {
        DATA_TABLES.forEach(table -> assertEquals(0, count(table), table));
    }

    private void assertRowCounts(Map<String, Integer> expectedCounts) {
        expectedCounts.forEach((table, expected) -> assertEquals(expected.intValue(), count(table), table));
    }

    private List<String> migrationScripts() {
        return jdbc.queryForList("""
                SELECT regexp_replace(script, '^.*/', '') FROM flyway_schema_history
                WHERE type IN ('SQL', 'SQL_BASELINE') ORDER BY installed_rank
                """, String.class);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private Map<String, String> dataFingerprints() {
        var result = new TreeMap<String, String>();
        DATA_TABLES.forEach(table -> result.put(table, fingerprint(table)));
        return result;
    }

    private String fingerprint(String table) {
        return jdbc.queryForObject("""
                SELECT md5(coalesce(string_agg(row_json, '' ORDER BY row_json), ''))
                FROM (SELECT row_to_json(row_data)::text AS row_json FROM %s row_data) rows
                """.formatted(table), String.class);
    }
}
