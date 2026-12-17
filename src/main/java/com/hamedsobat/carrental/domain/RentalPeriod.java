package com.hamedsobat.carrental.domain;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;

/** An immutable interval with an inclusive start and an exclusive end. */
public record RentalPeriod(Instant start, Instant end) {

    public RentalPeriod {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Start and end must be provided");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("End must be after start");
        }
    }

    /** A day means exactly 24 elapsed hours, independent of local time zones. */
    public static RentalPeriod startingAt(Instant start, int days) {
        if (start == null) {
            throw new IllegalArgumentException("Start must be provided");
        }
        if (days <= 0) {
            throw new IllegalArgumentException("Number of days must be positive");
        }

        try {
            return new RentalPeriod(start, start.plus(Duration.ofDays(days)));
        } catch (DateTimeException | ArithmeticException exception) {
            throw new IllegalArgumentException("Rental end is outside the supported time range", exception);
        }
    }

    public boolean overlaps(RentalPeriod other) {
        if (other == null) {
            throw new IllegalArgumentException("Other period must be provided");
        }
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
