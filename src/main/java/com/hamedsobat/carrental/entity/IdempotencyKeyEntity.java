package com.hamedsobat.carrental.entity;

import com.hamedsobat.carrental.entity.id.IdempotencyKeyId;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKeyEntity {
    @EmbeddedId
    private IdempotencyKeyId id;
    @Column(name = "request_hash", nullable = false, length = 64, updatable = false)
    private String requestHash;
    @Column(name = "reservation_id")
    private UUID reservationId;
    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected IdempotencyKeyEntity() { }

    public String getRequestHash() { return requestHash; }
    public UUID getReservationId() { return reservationId; }
    public void complete(UUID reservationId) { this.reservationId = reservationId; }
}
