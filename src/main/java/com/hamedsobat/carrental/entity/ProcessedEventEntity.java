package com.hamedsobat.carrental.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "processed_events")
public class ProcessedEventEntity {
    @Id @Column(name = "event_id") private UUID eventId;
    @Generated(event = EventType.INSERT)
    @Column(name = "processed_at", nullable = false, insertable = false, updatable = false) private Instant processedAt;

    protected ProcessedEventEntity() { }
}
