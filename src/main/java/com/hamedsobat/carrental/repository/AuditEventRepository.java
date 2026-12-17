package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.entity.AuditEventEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEventEntity, UUID> {
    List<AuditEventEntity> findTop50ByOrderByCreatedAtDesc();
}
