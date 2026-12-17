package com.hamedsobat.carrental.entity;

import com.hamedsobat.carrental.domain.CarType;
import com.hamedsobat.carrental.domain.RentalPeriod;
import com.hamedsobat.carrental.domain.ReservationStatus;
import com.hamedsobat.carrental.entity.base.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "reservations")
public class ReservationEntity extends AssignedIdEntity<UUID> {
    @Id
    private UUID id;

    @Generated(event = EventType.INSERT)
    @Column(nullable = false, length = 40, insertable = false, updatable = false)
    private String reference;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "car_type", nullable = false, updatable = false, length = 10)
    private CarType carType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", insertable = false, updatable = false)
    private BranchEntity branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "car_type", insertable = false, updatable = false)
    private CarCategoryEntity category;

    @Column(name = "customer_id", nullable = false, updatable = false, length = 160)
    private String customerId;

    @Column(name = "customer_name", nullable = false, updatable = false, length = 120)
    private String customerName;

    @Column(name = "starts_at", nullable = false, updatable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false, updatable = false)
    private Instant endsAt;

    @Column(nullable = false, updatable = false)
    private int days;

    @Column(name = "daily_rate", nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal dailyRate;

    @Column(name = "total_price", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency = "PLN";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ReservationStatus status = ReservationStatus.CONFIRMED;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected ReservationEntity() { }

    public static ReservationEntity confirmed(
            FleetCapacityEntity fleet, String customerId, String customerName, RentalPeriod period, int days) {
        ReservationEntity reservation = new ReservationEntity();
        reservation.id = UUID.randomUUID();
        reservation.branch = fleet.getBranch();
        reservation.category = fleet.getCategory();
        reservation.branchId = fleet.getId().getBranchId();
        reservation.carType = fleet.getId().getCarType();
        reservation.customerId = customerId;
        reservation.customerName = customerName;
        reservation.startsAt = period.start();
        reservation.endsAt = period.end();
        reservation.days = days;
        reservation.dailyRate = fleet.getDailyRate();
        reservation.totalPrice = reservation.dailyRate.multiply(BigDecimal.valueOf(days));
        return reservation;
    }

    public boolean isCancelled() {
        return status == ReservationStatus.CANCELLED;
    }

    public void cancel(Instant cancellationTime) {
        status = ReservationStatus.CANCELLED;
        // Match PostgreSQL precision before returning the managed entity as a response.
        cancelledAt = cancellationTime.truncatedTo(ChronoUnit.MICROS);
    }

    @Override
    public UUID getId() { return id; }
    public String getReference() { return reference; }
    public UUID getBranchId() { return branchId; }
    public CarType getCarType() { return carType; }
    public BranchEntity getBranch() { return branch; }
    public CarCategoryEntity getCategory() { return category; }
    public String getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public int getDays() { return days; }
    public BigDecimal getDailyRate() { return dailyRate; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public String getCurrency() { return currency; }
    public ReservationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCancelledAt() { return cancelledAt; }
}
