package com.hamedsobat.carrental.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Booking rules shared by availability searches and reservation creation. */
public final class RentalPolicy {
    public static final int MIN_RENTAL_DAYS = 1;
    public static final int MAX_RENTAL_DAYS = 365;

    private static final int PICKUP_HORIZON_DAYS = 730;

    private RentalPolicy() { }

    public static RentalPeriod createPeriod(Instant pickup, int days) {
        if (days < MIN_RENTAL_DAYS || days > MAX_RENTAL_DAYS) {
            throw new IllegalArgumentException(
                    "Rental length must be between " + MIN_RENTAL_DAYS + " and " + MAX_RENTAL_DAYS + " days");
        }
        if (pickup != null && !pickup.equals(pickup.truncatedTo(ChronoUnit.MICROS))) {
            throw new IllegalArgumentException("Pickup precision must not exceed microseconds");
        }
        return RentalPeriod.startingAt(pickup, days);
    }

    public static void validateNewPickup(Instant pickup, Instant now) {
        if (pickup.isBefore(now)) {
            throw new IllegalArgumentException("Pickup must be in the future");
        }
        if (pickup.isAfter(now.plus(PICKUP_HORIZON_DAYS, ChronoUnit.DAYS))) {
            throw new IllegalArgumentException("Pickup must be within the next two years");
        }
    }

    public static void validateSearchPickup(Instant pickup, Instant now) {
        Instant earliestPickup = now.minus(1, ChronoUnit.DAYS);
        Instant latestPickup = now.plus(PICKUP_HORIZON_DAYS, ChronoUnit.DAYS);
        if (pickup.isBefore(earliestPickup) || pickup.isAfter(latestPickup)) {
            throw new IllegalArgumentException("Choose a pickup time within the next two years");
        }
    }
}
