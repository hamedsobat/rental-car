package com.hamedsobat.carrental.entity.id;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class IdempotencyKeyId implements Serializable {
    @Column(name = "customer_id", nullable = false, length = 160)
    private String customerId;
    @Column(name = "request_key", nullable = false, length = 100)
    private String requestKey;

    protected IdempotencyKeyId() { }

    public IdempotencyKeyId(String customerId, String requestKey) {
        this.customerId = Objects.requireNonNull(customerId);
        this.requestKey = Objects.requireNonNull(requestKey);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof IdempotencyKeyId id
                && customerId.equals(id.customerId) && requestKey.equals(id.requestKey);
    }

    @Override public int hashCode() { return Objects.hash(customerId, requestKey); }
}
