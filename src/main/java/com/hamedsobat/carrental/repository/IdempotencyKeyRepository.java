package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.entity.IdempotencyKeyEntity;
import com.hamedsobat.carrental.entity.id.IdempotencyKeyId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKeyEntity, IdempotencyKeyId> {
    // A check-then-save cannot claim an absent key safely across concurrent transactions.
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO idempotency_keys(customer_id, request_key, request_hash)
            VALUES (:customerId, :key, :hash) ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int claim(@Param("customerId") String customerId, @Param("key") String key, @Param("hash") String hash);
}
