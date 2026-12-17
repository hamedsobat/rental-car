package com.hamedsobat.carrental.dto.response;

import com.hamedsobat.carrental.domain.CarType;

import java.math.BigDecimal;
import java.util.UUID;

public record FleetCapacityResponse(UUID branchId, CarType carType, int capacity, BigDecimal dailyRate) {
}
