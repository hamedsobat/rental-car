package com.hamedsobat.carrental.mapper;

import com.hamedsobat.carrental.dto.response.FleetAvailabilityResponse;
import com.hamedsobat.carrental.dto.response.FleetCapacityResponse;
import com.hamedsobat.carrental.entity.CarCategoryEntity;
import com.hamedsobat.carrental.entity.FleetCapacityEntity;

public final class FleetMapper {
    private FleetMapper() { }

    public static FleetAvailabilityResponse toAvailabilityResponse(FleetCapacityEntity fleet, int available) {
        CarCategoryEntity category = fleet.getCategory();
        return new FleetAvailabilityResponse(fleet.getId().getBranchId(), fleet.getId().getCarType(),
                category.getName(), category.getTagline(), category.getDescription(), category.getSeats(),
                category.getBags(), category.getTransmission(), category.getFuel(), fleet.getCapacity(),
                fleet.getDailyRate(), available, "PLN");
    }

    public static FleetCapacityResponse toCapacityResponse(FleetCapacityEntity fleet) {
        return new FleetCapacityResponse(fleet.getId().getBranchId(), fleet.getId().getCarType(),
                fleet.getCapacity(), fleet.getDailyRate());
    }
}
