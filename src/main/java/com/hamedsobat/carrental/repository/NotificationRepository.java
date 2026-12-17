package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.entity.NotificationEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {
    List<NotificationEntity> findTop20ByCustomerIdOrderByCreatedAtDesc(String customerId);
}
