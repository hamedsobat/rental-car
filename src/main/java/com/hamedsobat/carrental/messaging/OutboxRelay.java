package com.hamedsobat.carrental.messaging;

import com.hamedsobat.carrental.entity.OutboxEventEntity;
import com.hamedsobat.carrental.entity.OutboxEventStatus;
import com.hamedsobat.carrental.repository.OutboxEventRepository;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@ConditionalOnProperty(name = "app.outbox.enabled", havingValue = "true")
public class OutboxRelay {
    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int MAX_EVENTS_PER_RUN = 10;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private MessagePublisher messagePublisher;

    @Autowired
    private Clock clock;

    @Autowired
    private MeterRegistry meterRegistry;

    @PostConstruct
    void registerMetrics() {
        meterRegistry.gauge("drive.outbox.pending", outboxEventRepository,
                repository -> repository.countByStatus(OutboxEventStatus.PENDING));
    }

    @Scheduled(fixedDelayString = "${app.outbox.delay:1000}")
    public void publishPending() {
        for (int processed = 0; processed < MAX_EVENTS_PER_RUN; processed++) {
            Boolean foundEvent = transactionTemplate.execute(status -> processNextEvent());
            if (!Boolean.TRUE.equals(foundEvent)) {
                return;
            }
        }
    }

    private boolean processNextEvent() {
        Optional<OutboxEventEntity> pending = outboxEventRepository.findNextForUpdate();
        if (pending.isEmpty()) {
            return false;
        }

        OutboxEventEntity event = pending.orElseThrow();
        try {
            messagePublisher.publish(event.getPayload());
            event.markPublished(clock.instant());
            meterRegistry.counter("drive.outbox.deliveries", "outcome", "published").increment();
        } catch (Exception exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            event.recordFailure(clock.instant(), exception.getClass().getSimpleName());
            meterRegistry.counter("drive.outbox.deliveries", "outcome", "retry").increment();
            LOG.warn("Outbox event {} delivery failed; retry scheduled", event.getId());
        }
        return true;
    }
}
