package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.entity.OutboxEventEntity;
import com.hamedsobat.carrental.entity.OutboxEventStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, UUID> {
    long countByStatus(OutboxEventStatus status);

    // PostgreSQL worker coordination: a busy event must not block other relay instances.
    @Query(value = """
            SELECT * FROM outbox_events WHERE status = 'PENDING' AND next_attempt_at <= now()
            ORDER BY created_at LIMIT 1 FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<OutboxEventEntity> findNextForUpdate();
}
