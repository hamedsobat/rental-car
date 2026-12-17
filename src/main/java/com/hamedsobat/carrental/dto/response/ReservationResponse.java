package com.hamedsobat.carrental.dto.response;

import com.hamedsobat.carrental.domain.CarType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        String reference,
        UUID branchId,
        String branchName,
        String city,
        CarType carType,
        String carName,
        String customerId,
        String customerName,
        Instant startsAt,
        Instant endsAt,
        int days,
        BigDecimal dailyRate,
        BigDecimal totalPrice,
        String currency,
        String status,
        Instant createdAt,
        Instant cancelledAt) {
}
