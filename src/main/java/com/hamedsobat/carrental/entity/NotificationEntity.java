package com.hamedsobat.carrental.entity;

import com.hamedsobat.carrental.entity.base.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "notifications")
public class NotificationEntity extends AssignedIdEntity<UUID> {
    @Id private UUID id;
    @Column(name = "event_id", nullable = false, unique = true) private UUID eventId;
    @Column(name = "customer_id", nullable = false, length = 160) private String customerId;
    @Column(nullable = false, length = 300) private String message;
    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false) private Instant createdAt;

    protected NotificationEntity() { }

    public NotificationEntity(UUID eventId, String customerId, String message) {
        this.id = UUID.randomUUID();
        this.eventId = eventId;
        this.customerId = customerId;
        this.message = message;
    }

    @Override public UUID getId() { return id; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
