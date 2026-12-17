package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.entity.FleetCapacityEntity;
import com.hamedsobat.carrental.entity.id.FleetCapacityId;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FleetCapacityRepository extends JpaRepository<FleetCapacityEntity, FleetCapacityId> {
    @EntityGraph(attributePaths = {"branch", "category"})
    List<FleetCapacityEntity> findByIdBranchIdOrderByDailyRateAsc(UUID branchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FleetCapacityEntity f where f.id = :id")
    Optional<FleetCapacityEntity> findForUpdate(@Param("id") FleetCapacityId id);
}
