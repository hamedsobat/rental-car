package com.hamedsobat.carrental.controller;

import com.hamedsobat.carrental.domain.CarType;
import com.hamedsobat.carrental.dto.request.UpdateFleetCapacityRequest;
import com.hamedsobat.carrental.dto.response.FleetAvailabilityResponse;
import com.hamedsobat.carrental.dto.response.FleetCapacityResponse;
import com.hamedsobat.carrental.security.AuthenticatedUser;
import com.hamedsobat.carrental.service.FleetService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.hamedsobat.carrental.domain.RentalPolicy.MAX_RENTAL_DAYS;
import static com.hamedsobat.carrental.domain.RentalPolicy.MIN_RENTAL_DAYS;

@RestController
@RequestMapping("/api/v1")
public class FleetController {
    @Autowired
    private FleetService fleetService;

    @GetMapping("/fleet")
    public List<FleetAvailabilityResponse> findAvailability(
            @RequestParam UUID branchId,
            @RequestParam Instant startsAt,
            @RequestParam @Min(MIN_RENTAL_DAYS) @Max(MAX_RENTAL_DAYS) int days) {
        return fleetService.findAvailability(branchId, startsAt, days);
    }

    @PutMapping("/admin/fleet/{branchId}/{type}")
    @PreAuthorize("hasRole('OPERATOR')")
    public FleetCapacityResponse updateCapacity(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID branchId,
            @PathVariable CarType type,
            @Valid @RequestBody UpdateFleetCapacityRequest request) {
        return fleetService.updateCapacity(
                AuthenticatedUser.fromJwt(jwt), branchId, type, request.capacity(), request.dailyRate());
    }
}
