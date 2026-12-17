package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.entity.ProcessedEventEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEventEntity, UUID> {
    @Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO processed_events(event_id) VALUES (:id) ON CONFLICT DO NOTHING", nativeQuery = true)
    int claim(@Param("id") UUID id);
}
