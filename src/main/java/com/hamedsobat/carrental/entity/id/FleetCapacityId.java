package com.hamedsobat.carrental.entity.id;

import com.hamedsobat.carrental.domain.CarType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class FleetCapacityId implements Serializable {
    @Column(name = "branch_id", nullable = false)
    private UUID branchId;
    @Enumerated(EnumType.STRING)
    @Column(name = "car_type", nullable = false, length = 10)
    private CarType carType;

    protected FleetCapacityId() { }

    public FleetCapacityId(UUID branchId, CarType carType) {
        this.branchId = Objects.requireNonNull(branchId);
        this.carType = Objects.requireNonNull(carType);
    }

    public UUID getBranchId() { return branchId; }
    public CarType getCarType() { return carType; }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof FleetCapacityId id
                && branchId.equals(id.branchId) && carType == id.carType;
    }

    @Override
    public int hashCode() { return Objects.hash(branchId, carType); }
}
