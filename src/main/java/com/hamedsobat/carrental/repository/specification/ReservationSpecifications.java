package com.hamedsobat.carrental.repository.specification;

import com.hamedsobat.carrental.domain.ReservationStatus;
import com.hamedsobat.carrental.entity.ReservationEntity;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class ReservationSpecifications {
    private ReservationSpecifications() { }

    public static Specification<ReservationEntity> matching(String customerIdFilter, ReservationStatus statusFilter) {
        return (root, query, builder) -> {
            List<Predicate> filters = new ArrayList<>();
            if (customerIdFilter != null) {
                filters.add(builder.equal(root.get("customerId"), customerIdFilter));
            }
            if (statusFilter != null) {
                filters.add(builder.equal(root.get("status"), statusFilter));
            }
            return builder.and(filters.toArray(Predicate[]::new));
        };
    }
}
