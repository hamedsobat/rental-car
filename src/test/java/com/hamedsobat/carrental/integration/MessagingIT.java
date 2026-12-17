package com.hamedsobat.carrental.integration;

import com.hamedsobat.carrental.config.RabbitMqConfiguration;
import com.hamedsobat.carrental.dto.request.CreateReservationRequest;
import com.hamedsobat.carrental.messaging.OutboxRelay;
import com.hamedsobat.carrental.security.AuthenticatedUser;
import com.hamedsobat.carrental.service.ReservationService;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import static com.hamedsobat.carrental.domain.CarType.SEDAN;
import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = "app.outbox.enabled=true")
@ActiveProfiles("test")
class MessagingIT {
    private static final PostgreSQLContainer DATABASE = TestDatabase.start();
    private static final RabbitMQContainer BROKER = new RabbitMQContainer("rabbitmq:4.2-management-alpine")
            .withAdminUser("drive").withAdminPassword("test-broker-password");

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        BROKER.start();
        TestDatabase.register(registry, DATABASE);
        registry.add("spring.rabbitmq.host", BROKER::getHost);
        registry.add("spring.rabbitmq.port", BROKER::getAmqpPort);
        registry.add("spring.rabbitmq.username", BROKER::getAdminUsername);
        registry.add("spring.rabbitmq.password", BROKER::getAdminPassword);
    }

    @BeforeAll
    static void loadCatalog(@Autowired JdbcTemplate jdbc) throws IOException {
        TestDatabase.loadSampleData(jdbc);
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ReservationService reservations;
    @Autowired private OutboxRelay relay;
    @Autowired private AmqpAdmin admin;
    @MockitoSpyBean private RabbitTemplate rabbit;
    @MockitoBean private TaskScheduler scheduler; // Each test controls when the relay runs.

    private final AuthenticatedUser customer = new AuthenticatedUser("message-customer", "Alex", false);
    private UUID reservationId;

    @BeforeEach
    void bookAVehicle() {
        jdbc.execute("""
                TRUNCATE notifications, processed_events, outbox_events, audit_events, idempotency_keys, reservations
                """);
        var pickup = Instant.now().plus(10, DAYS).truncatedTo(SECONDS);
        var request = new CreateReservationRequest(UUID.fromString(TestDatabase.KRAKOW), SEDAN, pickup, 1);
        reservationId = reservations.createReservation(customer, request, "booking").reservation().id();
    }

    @Test
    void committedEventsReachRabbitAndRedeliveryDoesNotDuplicateNotifications() {
        relay.publishPending();
        await().atMost(Duration.ofSeconds(15)).untilAsserted(this::assertOnePublishedNotification);

        String payload = jdbc.queryForObject("SELECT payload::text FROM outbox_events", String.class);
        rabbit.convertAndSend("drive.events", "reservation", payload);
        reservations.cancelReservation(customer, reservationId);
        relay.publishPending();

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertThat(count("SELECT count(*) FROM notifications")).isEqualTo(2);
            assertThat(count("SELECT count(*) FROM processed_events")).isEqualTo(2);
            assertThat(count("SELECT count(*) FROM outbox_events WHERE status = 'PUBLISHED'")).isEqualTo(2);
            assertThat(admin.getQueueInfo(RabbitMqConfiguration.QUEUE).getMessageCount()).isZero();
        });
    }

    @Test
    void failedDeliveryStaysPendingAndPublishesWhenTheBrokerRecovers() {
        makeBrokerUnavailable();
        relay.publishPending();
        assertDelivery("PENDING", 1);

        doCallRealMethod().when(rabbit).convertAndSend(anyString(), anyString(), anyString(), any(CorrelationData.class));
        makeDeliveryDue();
        relay.publishPending();

        assertDelivery("PUBLISHED", 2);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(this::assertOnePublishedNotification);
    }

    @Test
    void stopsAfterTenFailedDeliveriesAndKeepsTheBookingConfirmed() {
        makeBrokerUnavailable();
        for (int attempt = 0; attempt < 10; attempt++) {
            makeDeliveryDue();
            relay.publishPending();
        }

        assertDelivery("FAILED", 10);
        assertThat(jdbc.queryForObject("SELECT status FROM reservations", String.class)).isEqualTo("CONFIRMED");

        makeDeliveryDue();
        relay.publishPending();
        verify(rabbit, times(10)).convertAndSend(anyString(), anyString(), anyString(), any(CorrelationData.class));
    }

    private void makeBrokerUnavailable() {
        doThrow(new AmqpConnectException(new IOException("Broker offline"))).when(rabbit)
                .convertAndSend(anyString(), anyString(), anyString(), any(CorrelationData.class));
    }

    private void makeDeliveryDue() {
        jdbc.update("UPDATE outbox_events SET next_attempt_at = now()");
    }

    private void assertOnePublishedNotification() {
        assertThat(count("SELECT count(*) FROM notifications")).isOne();
        assertThat(count("SELECT count(*) FROM outbox_events WHERE status = 'PUBLISHED'")).isOne();
    }

    private void assertDelivery(String status, int attempts) {
        assertThat(jdbc.queryForMap("SELECT status, attempts FROM outbox_events"))
                .containsEntry("status", status).containsEntry("attempts", attempts);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
