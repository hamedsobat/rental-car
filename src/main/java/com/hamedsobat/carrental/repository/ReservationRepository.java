package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.domain.CarType;
import com.hamedsobat.carrental.domain.RentalPeriod;
import com.hamedsobat.carrental.domain.ReservationStatus;
import com.hamedsobat.carrental.entity.ReservationEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository
        extends JpaRepository<ReservationEntity, UUID>, JpaSpecificationExecutor<ReservationEntity> {
    @Override
    @EntityGraph(attributePaths = {"branch", "category"})
    Optional<ReservationEntity> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = {"branch", "category"})
    Page<ReservationEntity> findAll(Specification<ReservationEntity> specification, Pageable pageable);

    // Project the time windows required for capacity calculations.
    @Query("""
            select new com.hamedsobat.carrental.domain.RentalPeriod(r.startsAt, r.endsAt)
            from ReservationEntity r
            where r.branchId = :branchId
              and r.carType = :carType
              and r.status = :status
              and r.startsAt < :end
              and r.endsAt > :start
            """)
    List<RentalPeriod> findOverlappingPeriods(
            @Param("branchId") UUID branchId,
            @Param("carType") CarType carType,
            @Param("status") ReservationStatus status,
            @Param("start") Instant start,
            @Param("end") Instant end);

    @Query("""
            select new com.hamedsobat.carrental.domain.RentalPeriod(r.startsAt, r.endsAt)
            from ReservationEntity r
            where r.branchId = :branchId
              and r.carType = :carType
              and r.status = :status
              and r.endsAt > :cutoff
            """)
    List<RentalPeriod> findPeriodsEndingAfter(
            @Param("branchId") UUID branchId,
            @Param("carType") CarType carType,
            @Param("status") ReservationStatus status,
            @Param("cutoff") Instant cutoff);

    long countByStatusAndStartsAtAfter(ReservationStatus status, Instant now);

    long countByCustomerIdAndStatusAndStartsAtAfter(String customerId, ReservationStatus status, Instant now);
}
