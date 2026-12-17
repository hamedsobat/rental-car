package com.hamedsobat.carrental.entity;

import com.hamedsobat.carrental.entity.OutboxEventStatus;
import com.hamedsobat.carrental.entity.base.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "outbox_events")
public class OutboxEventEntity extends AssignedIdEntity<UUID> {
    @Id private UUID id;
    @Column(name = "event_type", nullable = false, length = 80, updatable = false) private String eventType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false) private String payload;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12) private OutboxEventStatus status = OutboxEventStatus.PENDING;
    @Column(nullable = false) private int attempts;
    @Generated(event = EventType.INSERT)
    @Column(name = "next_attempt_at", nullable = false, insertable = false) private Instant nextAttemptAt;
    @Column(name = "last_error", length = 500) private String lastError;
    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false) private Instant createdAt;
    @Column(name = "published_at") private Instant publishedAt;

    protected OutboxEventEntity() { }

    public OutboxEventEntity(UUID id, String eventType, String payload) {
        this.id = id;
        this.eventType = eventType;
        this.payload = payload;
    }

    public void markPublished(Instant now) {
        status = OutboxEventStatus.PUBLISHED;
        publishedAt = now;
        attempts++;
        lastError = null;
    }

    public void recordFailure(Instant now, String error) {
        attempts++;
        status = attempts >= 10 ? OutboxEventStatus.FAILED : OutboxEventStatus.PENDING;
        nextAttemptAt = now.plusSeconds(Math.min(300, 1L << Math.min(attempts, 8)));
        lastError = error;
    }

    @Override public UUID getId() { return id; }
    public String getPayload() { return payload; }
}
