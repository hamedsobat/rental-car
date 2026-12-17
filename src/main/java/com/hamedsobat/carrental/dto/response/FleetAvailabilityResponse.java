package com.hamedsobat.carrental.dto.response;

import com.hamedsobat.carrental.domain.CarType;
import java.math.BigDecimal;
import java.util.UUID;

public record FleetAvailabilityResponse(UUID branchId, CarType carType, String name, String tagline, String description,
                                        int seats, int bags, String transmission, String fuel, int capacity,
                                        BigDecimal dailyRate, int available, String currency) {
}
