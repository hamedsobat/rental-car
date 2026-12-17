package com.hamedsobat.carrental.entity;

import com.hamedsobat.carrental.entity.id.FleetCapacityId;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "fleet_capacity")
public class FleetCapacityEntity {
    @EmbeddedId
    private FleetCapacityId id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", insertable = false, updatable = false)
    private BranchEntity branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "car_type", insertable = false, updatable = false)
    private CarCategoryEntity category;
    @Column(nullable = false)
    private int capacity;
    @Column(name = "daily_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal dailyRate;

    protected FleetCapacityEntity() { }

    public FleetCapacityId getId() { return id; }
    public BranchEntity getBranch() { return branch; }
    public CarCategoryEntity getCategory() { return category; }
    public int getCapacity() { return capacity; }
    public BigDecimal getDailyRate() { return dailyRate; }

    public void changeCapacityAndRate(int capacity, BigDecimal dailyRate) {
        this.capacity = capacity;
        this.dailyRate = dailyRate;
    }
}
