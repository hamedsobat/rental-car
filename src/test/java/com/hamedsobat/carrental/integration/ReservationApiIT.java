package com.hamedsobat.carrental.integration;

import com.hamedsobat.carrental.domain.CarType;
import com.hamedsobat.carrental.dto.response.FleetAvailabilityResponse;
import com.hamedsobat.carrental.dto.response.LoginResponse;
import com.hamedsobat.carrental.dto.response.ReservationResponse;
import com.hamedsobat.carrental.messaging.event.ReservationEvent;
import com.hamedsobat.carrental.service.NotificationService;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

import static com.hamedsobat.carrental.domain.CarType.SEDAN;
import static com.hamedsobat.carrental.domain.CarType.SUV;
import static com.hamedsobat.carrental.domain.CarType.VAN;
import static com.hamedsobat.carrental.integration.TestDatabase.GDANSK;
import static com.hamedsobat.carrental.integration.TestDatabase.KRAKOW;
import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.outbox.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false"
})
@ActiveProfiles("test")
class ReservationApiIT {
    private static final String RESERVATIONS = "/reservations";
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final String REPLAYED = "Idempotency-Replayed";
    private static final String SEDAN_FLEET = "/admin/fleet/" + KRAKOW + "/SEDAN";
    private static final PostgreSQLContainer DATABASE = TestDatabase.start();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry, DATABASE);
    }

    @BeforeAll
    static void loadCatalog(@Autowired JdbcTemplate jdbc) throws IOException {
        TestDatabase.loadSampleData(jdbc);
    }

    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtEncoder encoder;
    @Autowired private ObjectMapper json;
    @Autowired private NotificationService notifications;
    @MockitoBean private Clock clock;
    @Value("${app.auth.issuer}") private String issuer;
    @Value("${app.auth.secret}") private String signingSecret;

    private Instant now;
    private Instant pickup;
    private String customerToken;
    private RestTestClient anonymous;
    private RestTestClient customer;
    private RestTestClient otherCustomer;
    private RestTestClient operator;

    @BeforeEach
    void resetReservationsAndFleet() {
        jdbc.execute("""
                TRUNCATE notifications, processed_events, outbox_events, audit_events,
                         idempotency_keys, reservations, user_accounts, sample_data_history
                """);
        jdbc.update("UPDATE fleet_capacity SET capacity = 2, daily_rate = 180");

        now = Instant.now().truncatedTo(SECONDS);
        when(clock.instant()).thenReturn(now);
        pickup = now.plus(10, DAYS);
        customerToken = token("customer-a", "CUSTOMER");
        anonymous = apiAt(port);
        customer = authenticated(anonymous, customerToken);
        otherCustomer = authenticated(anonymous, token("customer-b", "CUSTOMER"));
        operator = authenticated(anonymous, token("operator", "OPERATOR"));
    }

    @Nested
    class Booking {
        @Test
        void confirmsTheBookingAtTheQuotedRateAndRecordsItsEvents() {
            var response = book("quote", SEDAN, 3).expectStatus().isCreated()
                    .expectHeader().exists("X-Request-ID")
                    .expectBody(ReservationResponse.class).returnResult();
            var reservation = response.getResponseBody();

            assertThat(reservation.status()).isEqualTo("CONFIRMED");
            assertThat(reservation.endsAt()).isEqualTo(pickup.plus(3, DAYS));
            assertThat(reservation.totalPrice()).isEqualByComparingTo("540");
            assertThat(response.getResponseHeaders().getLocation()).hasToString("/api/v1/reservations/" + reservation.id());
            assertThat(rowCount("reservations")).isOne();
            assertRecordedEvents("RESERVATION_CONFIRMED");
        }

        @Test
        void invalidBookingRequestsReturnBadRequest() {
            book("zero", SEDAN, 0).expectStatus().isBadRequest();
            book("too-long", SEDAN, 366).expectStatus().isBadRequest();
            book("past", SEDAN, now.minusSeconds(1), 1).expectStatus().isBadRequest();
            book("too-far", SEDAN, now.plus(731, DAYS), 1).expectStatus().isBadRequest();
            book("sub-microsecond", SEDAN, pickup.plusNanos(1), 1).expectStatus().isBadRequest();
            book(null, SEDAN, 1).expectStatus().isBadRequest();
            book(customer, "unknown-type", KRAKOW, "PLANE", pickup, 1).expectStatus().isBadRequest();

            assertThat(rowCount("reservations")).isZero();
        }

        @Test
        void auditWriteFailureRollsBackTheBookingAndItsSideEffects() {
            jdbc.execute("""
                    ALTER TABLE audit_events ADD CONSTRAINT reject_confirmation
                    CHECK (action <> 'RESERVATION_CONFIRMED')
                    """);
            try {
                book("rollback", SEDAN, 1).expectStatus().isEqualTo(INTERNAL_SERVER_ERROR);

                assertThat(rowCount("reservations")).isZero();
                assertThat(rowCount("idempotency_keys")).isZero();
                assertThat(rowCount("audit_events")).isZero();
                assertThat(rowCount("outbox_events")).isZero();
            } finally {
                jdbc.execute("ALTER TABLE audit_events DROP CONSTRAINT reject_confirmation");
            }
        }
    }

    @Nested
    class Availability {
        @Test
        void publicCatalogListsBranchesAndEveryCarType() {
            anonymous.get().uri("/branches").exchange().expectStatus().isOk()
                    .expectBody().jsonPath("$.length()").isEqualTo(3);
            var fleet = anonymous.get().uri("/fleet?branchId={branch}&startsAt={pickup}&days=3", KRAKOW, pickup)
                    .exchange().expectStatus().isOk()
                    .returnResult(new ParameterizedTypeReference<List<FleetAvailabilityResponse>>() { })
                    .getResponseBody();
            assertThat(fleet).extracting(FleetAvailabilityResponse::carType).containsExactlyInAnyOrder(SEDAN, SUV, VAN);
            assertThat(fleet).allSatisfy(type -> assertThat(type.available()).isEqualTo(2));
        }

        @ParameterizedTest
        @EnumSource(CarType.class)
        void rejectsTheThirdBookingWhenOnlyTwoVehiclesAreAvailable(CarType type) {
            book("first", type, 2).expectStatus().isCreated();
            book("second", type, 2).expectStatus().isCreated();

            expectConflict(book("third", type, 2), "NO_AVAILABILITY");
            assertThat(rowCount("reservations")).isEqualTo(2);
        }

        @Test
        void capacityIsIndependentForEachBranchAndCarType() {
            jdbc.update("UPDATE fleet_capacity SET capacity = 1");
            book("krakow-sedan", SEDAN, 1).expectStatus().isCreated();

            expectConflict(book("same-fleet", SEDAN, 1), "NO_AVAILABILITY");
            book("krakow-suv", SUV, 1).expectStatus().isCreated();
            book(customer, "gdansk-sedan", GDANSK, SEDAN.name(), pickup, 1).expectStatus().isCreated();
        }

        @Test
        void aVehicleIsAvailableAtReturnTimeButNotOneMicrosecondBefore() {
            setCapacity(SEDAN, 1);
            book("existing", SEDAN, 1).expectStatus().isCreated();
            Instant returnTime = pickup.plus(1, DAYS);

            expectConflict(book("overlap", SEDAN, returnTime.minusNanos(1_000), 1), "NO_AVAILABILITY");
            book("adjacent", SEDAN, returnTime, 1).expectStatus().isCreated();
        }

        @Test
        void adjacentBookingsUseOnlyOneVehicleAcrossTheCombinedPeriod() {
            book("day-one", SEDAN, 1).expectStatus().isCreated();
            book("day-two", SEDAN, pickup.plus(1, DAYS), 1).expectStatus().isCreated();

            book("both-days", SEDAN, 2).expectStatus().isCreated();
            expectConflict(book("full", SEDAN, 1), "NO_AVAILABILITY");
        }

        @Test
        void rejectsABookingWhenCapacityRunsOutMidwayThroughItsDates() {
            book("days-two-and-three", SUV, pickup.plus(1, DAYS), 2).expectStatus().isCreated();
            book("days-three-and-four", SUV, pickup.plus(2, DAYS), 2).expectStatus().isCreated();

            expectConflict(book("five-days", SUV, 5), "NO_AVAILABILITY");
        }
    }

    @Nested
    class Idempotency {
        @Test
        void matchingRetryReturnsTheSameBookingAndChangedDetailsConflict() {
            UUID originalId = created(book("retry", SUV, 2)).id();

            UUID replayedId = reservation(book("retry", SUV, 2).expectStatus().isOk()
                    .expectHeader().valueEquals(REPLAYED, "true")).id();

            assertThat(replayedId).isEqualTo(originalId);
            expectConflict(book("retry", SUV, 3), "IDEMPOTENCY_CONFLICT");
            assertThat(rowCount("reservations")).isOne();
            assertThat(rowCount("outbox_events")).isOne();
        }

        @Test
        void replaysTheOriginalBookingAfterPickup() {
            Instant originalPickup = Instant.parse("2020-05-01T10:00:00Z");
            when(clock.instant()).thenReturn(originalPickup.minus(1, DAYS));
            UUID originalId = created(book("original", SEDAN, originalPickup, 1)).id();
            // Previously stored keys must still match this request across releases.
            assertThat(jdbc.queryForObject("SELECT request_hash FROM idempotency_keys", String.class))
                    .isEqualTo("68bbb801c1ca4b59314038cd6c71b29afc15508c9aca1598e20fa1be6ba607ee");

            when(clock.instant()).thenReturn(originalPickup.plusSeconds(1));
            UUID replayedId = reservation(book("original", SEDAN, originalPickup, 1).expectStatus().isOk()
                    .expectHeader().valueEquals(REPLAYED, "true")).id();

            assertThat(replayedId).isEqualTo(originalId);
            assertThat(rowCount("reservations")).isOne();
            assertThat(rowCount("outbox_events")).isOne();
        }

        @Test
        void failedBookingLeavesTheKeyAvailableForRetry() {
            setCapacity(SEDAN, 0);
            expectConflict(book("retry", SEDAN, 1), "NO_AVAILABILITY");
            assertThat(rowCount("idempotency_keys")).isZero();

            setCapacity(SEDAN, 1);
            book("retry", SEDAN, 1).expectStatus().isCreated();
        }
    }

    @Nested
    class Cancellation {
        @Test
        void retryKeepsTheOriginalCancellationTimeAndCapacityBecomesAvailable() {
            setCapacity(SEDAN, 1);
            UUID id = created(book("original", SEDAN, 1)).id();
            expectConflict(book("replacement", SEDAN, 1), "NO_AVAILABILITY");

            var first = reservation(cancel(customer, id).expectStatus().isOk());
            when(clock.instant()).thenReturn(now.plusSeconds(1));
            var retry = reservation(cancel(customer, id).expectStatus().isOk());

            assertThat(first.status()).isEqualTo("CANCELLED");
            assertThat(first.cancelledAt()).isEqualTo(now);
            assertThat(retry.cancelledAt()).isEqualTo(first.cancelledAt());
            assertRecordedEvents("RESERVATION_CONFIRMED", "RESERVATION_CANCELLED");
            book("replacement", SEDAN, 1).expectStatus().isCreated();
        }
    }

    @Nested
    class Access {
        @Test
        void anonymousBookingReturnsAnUnauthorizedProblemResponse() {
            book(anonymous, "anonymous", KRAKOW, SEDAN.name(), pickup, 1).expectStatus().isUnauthorized()
                    .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void onlyTheOwnerAndAnOperatorCanSeeTheBooking() {
            UUID id = created(book("private", VAN, 1)).id();

            get(customer, id).expectStatus().isOk();
            get(otherCustomer, id).expectStatus().isNotFound();
            cancel(otherCustomer, id).expectStatus().isNotFound();
            get(operator, id).expectStatus().isOk();
            otherCustomer.get().uri(RESERVATIONS).exchange().expectStatus().isOk()
                    .expectBody().jsonPath("$.total").isEqualTo(0);
            customer.get().uri("/admin/audit").exchange().expectStatus().isForbidden();
        }

        @Test
        void listUsesTheRequestedPageSizeAndStatusFilter() {
            book("sedan", SEDAN, 1).expectStatus().isCreated();
            book("suv", SUV, 1).expectStatus().isCreated();

            customer.get().uri(RESERVATIONS + "?page=1&size=1").exchange().expectStatus().isOk()
                    .expectBody().jsonPath("$.total").isEqualTo(2)
                    .jsonPath("$.items.length()").isEqualTo(1);
            customer.get().uri(RESERVATIONS + "?status=CANCELLED").exchange().expectStatus().isOk()
                    .expectBody().jsonPath("$.total").isEqualTo(0);
            customer.get().uri(RESERVATIONS + "?size=0").exchange().expectStatus().isBadRequest();
        }

        @Test
        void notificationsAreVisibleOnlyToTheirCustomer() {
            book("notification", SEDAN, 1).expectStatus().isCreated();
            String payload = jdbc.queryForObject("SELECT payload::text FROM outbox_events", String.class);
            notifications.process(json.readValue(payload, ReservationEvent.class));

            customer.get().uri("/notifications").exchange().expectStatus().isOk()
                    .expectBody().jsonPath("$.length()").isEqualTo(1);
            otherCustomer.get().uri("/notifications").exchange().expectStatus().isOk()
                    .expectBody().jsonPath("$.length()").isEqualTo(0);
        }

        @Test
        void seededCustomerCanLogInAndTheWrongPasswordIsRejected() throws IOException {
            TestDatabase.loadSampleData(jdbc);

            String token = login("drive-demo").expectStatus().isOk()
                    .expectBody(LoginResponse.class)
                    .returnResult().getResponseBody().token();
            authenticated(anonymous, token).get().uri(RESERVATIONS).exchange().expectStatus().isOk();

            login("wrong-password").expectStatus().isUnauthorized();
        }
    }

    @Nested
    class FleetChanges {
        @Test
        void onlyAnOperatorCanUpdateCapacityAndCannotUndercutExistingBookings() {
            book("first", SEDAN, 2).expectStatus().isCreated();
            book("second", SEDAN, 2).expectStatus().isCreated();

            updateSedanFleet(customer, 1, "250").expectStatus().isForbidden();
            expectConflict(updateSedanFleet(operator, 1, "250"), "CAPACITY_COMMITTED");
            updateSedanFleet(operator, 3, "250").expectStatus().isOk();

            book("third", SEDAN, 2).expectStatus().isCreated();
        }

        @Test
        void priceChangesKeepExistingQuotesAndUseExactRatesForNewBookings() {
            updateSedanFleet(operator, 2, "180.25").expectStatus().isOk();
            var original = created(book("original-rate", SEDAN, 3));

            updateSedanFleet(operator, 2, "299.99").expectStatus().isOk();
            var existing = reservation(get(customer, original.id()).expectStatus().isOk());
            var newBooking = created(book("new-rate", SEDAN, 3));

            assertThat(original.totalPrice()).isEqualByComparingTo("540.75");
            assertThat(existing.totalPrice()).isEqualByComparingTo(original.totalPrice());
            assertThat(newBooking.totalPrice()).isEqualByComparingTo("899.97");
        }
    }

    @Nested
    class Concurrency {
        @Test
        @Timeout(30)
        void simultaneousRetriesCreateOnlyOneBooking() throws Exception {
            var statuses = ConcurrentCalls.run(12, caller -> book("same-key", SEDAN, 2).returnResult().getStatus());

            assertThat(statuses).hasSize(12).containsOnly(CREATED, OK).containsOnlyOnce(CREATED);
            assertThat(rowCount("reservations")).isOne();
            assertThat(rowCount("idempotency_keys")).isOne();
        }

        @Test
        @Timeout(45)
        void twoBackendProcessesShareTheSameCapacityLimit() throws Exception {
            try (var replica = BackendReplica.start(DATABASE, issuer, signingSecret)) {
                replica.awaitReadiness();
                var clients = List.of(customer, authenticated(apiAt(replica.port()), customerToken));

                var statuses = ConcurrentCalls.run(12, caller -> {
                    var target = clients.get(caller % clients.size());
                    return book(target, "across-processes-" + caller, KRAKOW, SEDAN.name(), pickup, 2)
                            .returnResult().getStatus();
                });

                assertThat(statuses).hasSize(12).containsOnly(CREATED, CONFLICT);
                assertThat(statuses).filteredOn(CREATED::equals).hasSize(2);
                assertThat(rowCount("reservations")).isEqualTo(2);
            }
        }

        @Test
        @Timeout(30)
        void simultaneousCancellationsRecordOnlyOneCancellationEvent() throws Exception {
            UUID id = created(book("original", SEDAN, 1)).id();

            var cancellations = ConcurrentCalls.run(8,
                    caller -> reservation(cancel(customer, id).expectStatus().isOk()));

            assertThat(cancellations).extracting(ReservationResponse::status).containsOnly("CANCELLED");
            assertRecordedEvents("RESERVATION_CONFIRMED", "RESERVATION_CANCELLED");
        }
    }

    private ResponseSpec book(String key, CarType type, int days) {
        return book(key, type, pickup, days);
    }

    private ResponseSpec book(String key, CarType type, Instant startsAt, int days) {
        return book(customer, key, KRAKOW, type.name(), startsAt, days);
    }

    private static ResponseSpec book(RestTestClient client, String key, String branch, String type,
                                     Instant startsAt, int days) {
        var request = client.post().uri(RESERVATIONS).contentType(MediaType.APPLICATION_JSON);
        if (key != null) {
            request.header(IDEMPOTENCY_KEY, key);
        }
        return request.body(Map.of("branchId", branch, "carType", type, "startsAt", startsAt.toString(), "days", days))
                .exchange();
    }

    private static ReservationResponse created(ResponseSpec response) {
        return reservation(response.expectStatus().isCreated());
    }

    private static ReservationResponse reservation(ResponseSpec response) {
        return response.expectBody(ReservationResponse.class).returnResult().getResponseBody();
    }

    private static void expectConflict(ResponseSpec response, String code) {
        response.expectStatus().isEqualTo(CONFLICT).expectBody().jsonPath("$.code").isEqualTo(code);
    }

    private static ResponseSpec get(RestTestClient client, UUID id) {
        return client.get().uri(RESERVATIONS + "/{id}", id).exchange();
    }

    private static ResponseSpec cancel(RestTestClient client, UUID id) {
        return client.post().uri(RESERVATIONS + "/{id}/cancellation", id).exchange();
    }

    private static ResponseSpec updateSedanFleet(RestTestClient client, int capacity, String dailyRate) {
        return client.put().uri(SEDAN_FLEET).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("capacity", capacity, "dailyRate", new BigDecimal(dailyRate))).exchange();
    }

    private ResponseSpec login(String password) {
        return anonymous.post().uri("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", "alex@drive.local", "password", password)).exchange();
    }

    private void setCapacity(CarType type, int capacity) {
        jdbc.update("UPDATE fleet_capacity SET capacity = ? WHERE branch_id = ?::uuid AND car_type = ?",
                capacity, KRAKOW, type.name());
    }

    private int rowCount(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private void assertRecordedEvents(String... types) {
        assertThat(jdbc.queryForList("SELECT action FROM audit_events", String.class)).containsExactlyInAnyOrder(types);
        assertThat(jdbc.queryForList("SELECT event_type FROM outbox_events", String.class)).containsExactlyInAnyOrder(types);
    }

    private static RestTestClient apiAt(int port) {
        var requests = new JdkClientHttpRequestFactory();
        requests.setReadTimeout(Duration.ofSeconds(10));
        return RestTestClient.bindToServer(requests).baseUrl("http://localhost:" + port + "/api/v1").build();
    }

    private static RestTestClient authenticated(RestTestClient client, String token) {
        return client.mutate().defaultHeaders(headers -> headers.setBearerAuth(token)).build();
    }

    private String token(String id, String role) {
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(id).issuedAt(now)
                .expiresAt(now.plusSeconds(3_600)).claim("name", id).claim("roles", List.of(role)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
