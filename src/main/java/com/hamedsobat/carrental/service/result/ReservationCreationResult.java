package com.hamedsobat.carrental.service.result;

import com.hamedsobat.carrental.dto.response.ReservationResponse;

public record ReservationCreationResult(ReservationResponse reservation, boolean replayed) {
    public static ReservationCreationResult created(ReservationResponse reservation) {
        return new ReservationCreationResult(reservation, false);
    }

    public static ReservationCreationResult replayed(ReservationResponse reservation) {
        return new ReservationCreationResult(reservation, true);
    }
}
