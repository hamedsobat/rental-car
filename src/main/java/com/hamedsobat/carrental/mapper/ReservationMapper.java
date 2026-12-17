package com.hamedsobat.carrental.mapper;

import com.hamedsobat.carrental.dto.response.ReservationResponse;
import com.hamedsobat.carrental.entity.BranchEntity;
import com.hamedsobat.carrental.entity.ReservationEntity;

public final class ReservationMapper {
    private ReservationMapper() { }

    public static ReservationResponse toResponse(ReservationEntity reservation) {
        BranchEntity pickupBranch = reservation.getBranch();
        return new ReservationResponse(
                reservation.getId(),
                reservation.getReference(),
                reservation.getBranchId(),
                pickupBranch.getName(),
                pickupBranch.getCity(),
                reservation.getCarType(),
                reservation.getCategory().getName(),
                reservation.getCustomerId(),
                reservation.getCustomerName(),
                reservation.getStartsAt(),
                reservation.getEndsAt(),
                reservation.getDays(),
                reservation.getDailyRate(),
                reservation.getTotalPrice(),
                reservation.getCurrency(),
                reservation.getStatus().name(),
                reservation.getCreatedAt(),
                reservation.getCancelledAt());
    }
}
