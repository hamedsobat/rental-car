package com.hamedsobat.carrental.entity;

import com.hamedsobat.carrental.entity.base.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "audit_events")
public class AuditEventEntity extends AssignedIdEntity<UUID> {
    @Id private UUID id;
    @Column(name = "actor_id", nullable = false, length = 160) private String actorId;
    @Column(nullable = false, length = 60) private String action;
    @Column(name = "entity_id", nullable = false, length = 160) private String entityId;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private String details;
    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false) private Instant createdAt;

    protected AuditEventEntity() { }

    public AuditEventEntity(String actorId, String action, String entityId, String details) {
        this.id = UUID.randomUUID();
        this.actorId = actorId;
        this.action = action;
        this.entityId = entityId;
        this.details = details;
    }

    @Override public UUID getId() { return id; }
    public String getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getEntityId() { return entityId; }
    public Instant getCreatedAt() { return createdAt; }
}
