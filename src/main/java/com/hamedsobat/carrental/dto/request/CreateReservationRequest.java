package com.hamedsobat.carrental.dto.request;

import com.hamedsobat.carrental.domain.CarType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

import static com.hamedsobat.carrental.domain.RentalPolicy.MAX_RENTAL_DAYS;
import static com.hamedsobat.carrental.domain.RentalPolicy.MIN_RENTAL_DAYS;

public record CreateReservationRequest(
        @NotNull UUID branchId,
        @NotNull CarType carType,
        @NotNull Instant startsAt,
        @Min(MIN_RENTAL_DAYS) @Max(MAX_RENTAL_DAYS) int days) {
}
