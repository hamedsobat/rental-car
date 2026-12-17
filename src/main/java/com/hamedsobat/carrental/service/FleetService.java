package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.domain.AvailabilityCalculator;
import com.hamedsobat.carrental.domain.CarType;
import com.hamedsobat.carrental.domain.RentalPeriod;
import com.hamedsobat.carrental.domain.RentalPolicy;
import com.hamedsobat.carrental.domain.ReservationStatus;
import com.hamedsobat.carrental.dto.response.FleetAvailabilityResponse;
import com.hamedsobat.carrental.dto.response.FleetCapacityResponse;
import com.hamedsobat.carrental.entity.FleetCapacityEntity;
import com.hamedsobat.carrental.entity.id.FleetCapacityId;
import com.hamedsobat.carrental.exception.BusinessConflictException;
import com.hamedsobat.carrental.exception.ForbiddenOperationException;
import com.hamedsobat.carrental.exception.ResourceNotFoundException;
import com.hamedsobat.carrental.mapper.FleetMapper;
import com.hamedsobat.carrental.repository.FleetCapacityRepository;
import com.hamedsobat.carrental.repository.ReservationRepository;
import com.hamedsobat.carrental.security.AuthenticatedUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FleetService {
    @Autowired
    private FleetCapacityRepository fleetCapacityRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private AuditService auditService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private Clock clock;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FleetAvailabilityResponse> findAvailability(UUID branchId, Instant pickup, int days) {
        RentalPeriod rentalPeriod = RentalPolicy.createPeriod(pickup, days);
        RentalPolicy.validateSearchPickup(pickup, clock.instant());

        List<FleetCapacityEntity> fleets = fleetCapacityRepository.findByIdBranchIdOrderByDailyRateAsc(branchId);
        if (fleets.isEmpty()) {
            throw new ResourceNotFoundException();
        }

        return fleets.stream()
                .map(fleet -> FleetMapper.toAvailabilityResponse(fleet, availableVehicles(fleet, rentalPeriod)))
                .toList();
    }

    /** Every inventory writer takes this guard in its own transaction before checking capacity. */
    @Transactional(propagation = Propagation.MANDATORY)
    public FleetCapacityEntity lockCapacity(UUID branchId, CarType carType) {
        FleetCapacityEntity fleet = fleetCapacityRepository.findForUpdate(new FleetCapacityId(branchId, carType))
                .orElseThrow(ResourceNotFoundException::new);
        // Taking a lock does not refresh state already in JPA's first-level cache.
        entityManager.refresh(fleet, LockModeType.PESSIMISTIC_WRITE);
        return fleet;
    }

    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    public int availableVehicles(FleetCapacityEntity fleet, RentalPeriod rentalPeriod) {
        FleetCapacityId fleetId = fleet.getId();
        List<RentalPeriod> confirmedPeriods = reservationRepository.findOverlappingPeriods(
                fleetId.getBranchId(), fleetId.getCarType(), ReservationStatus.CONFIRMED,
                rentalPeriod.start(), rentalPeriod.end());

        return fleet.getCapacity() - AvailabilityCalculator.peakOccupancy(confirmedPeriods, rentalPeriod);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 10)
    public FleetCapacityResponse updateCapacity(
            AuthenticatedUser user, UUID branchId, CarType carType, int newCapacity, BigDecimal dailyRate) {
        if (!user.operator()) {
            throw new ForbiddenOperationException();
        }

        FleetCapacityEntity fleet = lockCapacity(branchId, carType);
        int previousCapacity = fleet.getCapacity();
        Instant now = clock.instant();
        List<RentalPeriod> remainingReservations = reservationRepository.findPeriodsEndingAfter(
                branchId, carType, ReservationStatus.CONFIRMED, now);
        int committedCapacity = remainingReservations.stream()
                .map(RentalPeriod::end)
                .max(Instant::compareTo)
                .map(lastReturn -> AvailabilityCalculator.peakOccupancy(
                        remainingReservations, new RentalPeriod(now, lastReturn)))
                .orElse(0);

        if (committedCapacity > newCapacity) {
            throw new BusinessConflictException("CAPACITY_COMMITTED",
                    "Capacity cannot be reduced below existing confirmed reservations");
        }

        fleet.changeCapacityAndRate(newCapacity, dailyRate);
        auditService.record(user.id(), "FLEET_UPDATED", branchId + ":" + carType,
                Map.of("before", previousCapacity, "after", newCapacity, "dailyRate", dailyRate));
        return FleetMapper.toCapacityResponse(fleet);
    }
}
