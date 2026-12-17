package com.hamedsobat.carrental.integration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.postgresql.PostgreSQLContainer;

final class TestDatabase {
    static final String KRAKOW = "11111111-1111-1111-1111-111111111111";
    static final String GDANSK = "22222222-2222-2222-2222-222222222222";

    private TestDatabase() { }

    static PostgreSQLContainer start() {
        var database = new PostgreSQLContainer("postgres:17-alpine");
        database.start();
        return database;
    }

    static void register(DynamicPropertyRegistry registry, PostgreSQLContainer database) {
        registry.add("spring.datasource.url", database::getJdbcUrl);
        registry.add("spring.datasource.username", database::getUsername);
        registry.add("spring.datasource.password", database::getPassword);
    }

    static void loadSampleData(JdbcTemplate jdbc) throws IOException {
        jdbc.execute(new ClassPathResource("database/sample-data.sql").getContentAsString(StandardCharsets.UTF_8));
    }
}
