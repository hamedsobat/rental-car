package com.hamedsobat.carrental.controller;

import com.hamedsobat.carrental.domain.ReservationStatus;
import com.hamedsobat.carrental.dto.request.CreateReservationRequest;
import com.hamedsobat.carrental.dto.response.ReservationPageResponse;
import com.hamedsobat.carrental.dto.response.ReservationResponse;
import com.hamedsobat.carrental.security.AuthenticatedUser;
import com.hamedsobat.carrental.service.ReservationService;
import com.hamedsobat.carrental.service.result.ReservationCreationResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ReservationController.RESERVATIONS_PATH)
public class ReservationController {
    static final String RESERVATIONS_PATH = "/api/v1/reservations";

    @Autowired
    private ReservationService reservationService;

    @PostMapping
    public ResponseEntity<ReservationResponse> reserve(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReservationRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        ReservationCreationResult result = reservationService.createReservation(
                AuthenticatedUser.fromJwt(jwt), request, idempotencyKey);
        ReservationResponse reservation = result.reservation();
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;

        return ResponseEntity.status(status)
                .location(URI.create(RESERVATIONS_PATH + "/" + reservation.id()))
                .header("Idempotency-Replayed", Boolean.toString(result.replayed()))
                .body(reservation);
    }

    @GetMapping
    public ReservationPageResponse list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Pattern(regexp = "CONFIRMED|CANCELLED") String status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        ReservationStatus statusFilter = status == null ? null : ReservationStatus.valueOf(status);
        return reservationService.listReservations(AuthenticatedUser.fromJwt(jwt), statusFilter, page, size);
    }

    @GetMapping("/{id}")
    public ReservationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return reservationService.getReservation(AuthenticatedUser.fromJwt(jwt), id);
    }

    @PostMapping("/{id}/cancellation")
    public ReservationResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return reservationService.cancelReservation(AuthenticatedUser.fromJwt(jwt), id);
    }
}
