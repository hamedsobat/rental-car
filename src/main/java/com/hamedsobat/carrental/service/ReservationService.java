package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.domain.RentalPeriod;
import com.hamedsobat.carrental.domain.RentalPolicy;
import com.hamedsobat.carrental.domain.ReservationStatus;
import com.hamedsobat.carrental.dto.request.CreateReservationRequest;
import com.hamedsobat.carrental.dto.response.ReservationPageResponse;
import com.hamedsobat.carrental.dto.response.ReservationResponse;
import com.hamedsobat.carrental.entity.FleetCapacityEntity;
import com.hamedsobat.carrental.entity.ReservationEntity;
import com.hamedsobat.carrental.exception.BusinessConflictException;
import com.hamedsobat.carrental.exception.ResourceNotFoundException;
import com.hamedsobat.carrental.mapper.ReservationMapper;
import com.hamedsobat.carrental.repository.ReservationRepository;
import com.hamedsobat.carrental.repository.specification.ReservationSpecifications;
import com.hamedsobat.carrental.security.AuthenticatedUser;
import com.hamedsobat.carrental.service.result.ReservationCreationResult;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.hamedsobat.carrental.messaging.event.ReservationEventType.RESERVATION_CANCELLED;
import static com.hamedsobat.carrental.messaging.event.ReservationEventType.RESERVATION_CONFIRMED;

@Service
public class ReservationService {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
    private static final String BOOKING_REQUESTS_METRIC = "drive.booking.requests";

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private FleetService fleetService;

    @Autowired
    private IdempotencyService idempotencyService;

    @Autowired
    private ReservationEventService reservationEventService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private Clock clock;

    @Autowired
    private MeterRegistry meterRegistry;

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 10)
    public ReservationCreationResult createReservation(
            AuthenticatedUser customer, CreateReservationRequest request, String idempotencyKey) {
        RentalPeriod rentalPeriod = RentalPolicy.createPeriod(request.startsAt(), request.days());
        Optional<UUID> existingId = idempotencyService.claimOrFindReservation(customer.id(), idempotencyKey, request);

        // Replays remain valid even after the original pickup time has passed.
        if (existingId.isPresent()) {
            ReservationEntity existingReservation = findAccessibleReservation(customer, existingId.orElseThrow());
            return ReservationCreationResult.replayed(ReservationMapper.toResponse(existingReservation));
        }

        RentalPolicy.validateNewPickup(rentalPeriod.start(), clock.instant());
        FleetCapacityEntity fleet = fleetService.lockCapacity(request.branchId(), request.carType());
        requireAvailableVehicle(fleet, rentalPeriod);

        ReservationEntity reservation = ReservationEntity.confirmed(
                fleet, customer.id(), customer.name(), rentalPeriod, request.days());
        // The database assigns the reference and creation time used in the response and outbox event.
        ReservationEntity confirmedReservation = reservationRepository.saveAndFlush(reservation);
        idempotencyService.complete(customer.id(), idempotencyKey, confirmedReservation.getId());
        reservationEventService.record(customer.id(), confirmedReservation, RESERVATION_CONFIRMED);
        meterRegistry.counter(BOOKING_REQUESTS_METRIC, "outcome", "confirmed").increment();

        return ReservationCreationResult.created(ReservationMapper.toResponse(confirmedReservation));
    }

    @Transactional(readOnly = true)
    public ReservationResponse getReservation(AuthenticatedUser viewer, UUID reservationId) {
        return ReservationMapper.toResponse(findAccessibleReservation(viewer, reservationId));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReservationPageResponse listReservations(
            AuthenticatedUser viewer, ReservationStatus status, int page, int size) {
        String customerIdFilter = viewer.operator() ? null : viewer.id();
        Page<ReservationEntity> reservations = reservationRepository.findAll(
                ReservationSpecifications.matching(customerIdFilter, status),
                PageRequest.of(page, size, NEWEST_FIRST));
        List<ReservationResponse> items = reservations.map(ReservationMapper::toResponse).getContent();
        long upcoming = countUpcomingReservations(viewer, clock.instant());

        return new ReservationPageResponse(items, reservations.getTotalElements(), page, size, upcoming);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 10)
    public ReservationResponse cancelReservation(AuthenticatedUser actor, UUID reservationId) {
        ReservationEntity reservation = findAccessibleReservation(actor, reservationId);
        fleetService.lockCapacity(reservation.getBranchId(), reservation.getCarType());
        // Another request may have cancelled this reservation while we waited for the fleet lock.
        entityManager.refresh(reservation, LockModeType.PESSIMISTIC_WRITE);

        if (reservation.isCancelled()) {
            return ReservationMapper.toResponse(reservation);
        }

        Instant cancellationTime = clock.instant();
        if (!reservation.getStartsAt().isAfter(cancellationTime)) {
            throw new BusinessConflictException(
                    "RENTAL_STARTED", "A rental that has already started cannot be cancelled");
        }

        reservation.cancel(cancellationTime);
        reservationEventService.record(actor.id(), reservation, RESERVATION_CANCELLED);
        meterRegistry.counter("drive.booking.cancellations").increment();
        return ReservationMapper.toResponse(reservation);
    }

    private void requireAvailableVehicle(FleetCapacityEntity fleet, RentalPeriod rentalPeriod) {
        if (fleetService.availableVehicles(fleet, rentalPeriod) <= 0) {
            meterRegistry.counter(BOOKING_REQUESTS_METRIC, "outcome", "unavailable").increment();
            throw new BusinessConflictException("NO_AVAILABILITY",
                    "This car is fully booked for part of your dates. Try another type or pickup time.");
        }
    }

    private long countUpcomingReservations(AuthenticatedUser viewer, Instant now) {
        // The upcoming badge always counts confirmed future rentals, regardless of the list filter.
        if (viewer.operator()) {
            return reservationRepository.countByStatusAndStartsAtAfter(ReservationStatus.CONFIRMED, now);
        }
        return reservationRepository.countByCustomerIdAndStatusAndStartsAtAfter(
                viewer.id(), ReservationStatus.CONFIRMED, now);
    }

    private ReservationEntity findAccessibleReservation(AuthenticatedUser viewer, UUID reservationId) {
        ReservationEntity reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ResourceNotFoundException::new);
        if (!viewer.operator() && !reservation.getCustomerId().equals(viewer.id())) {
            throw new ResourceNotFoundException();
        }
        return reservation;
    }
}
