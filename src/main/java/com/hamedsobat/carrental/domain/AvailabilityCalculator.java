package com.hamedsobat.carrental.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.SortedMap;
import java.util.TreeMap;

/** Calculates peak concurrent occupancy within a requested rental period. */
public final class AvailabilityCalculator {
    private AvailabilityCalculator() { }

    public static int peakOccupancy(Collection<RentalPeriod> periods, RentalPeriod requested) {
        SortedMap<Instant, Integer> occupancyChanges = new TreeMap<>();
        for (RentalPeriod existing : periods) {
            if (!existing.overlaps(requested)) {
                continue;
            }
            Instant occupiedFrom = existing.start().isAfter(requested.start()) ? existing.start() : requested.start();
            Instant occupiedUntil = existing.end().isBefore(requested.end()) ? existing.end() : requested.end();
            occupancyChanges.merge(occupiedFrom, 1, Integer::sum);
            occupancyChanges.merge(occupiedUntil, -1, Integer::sum);
        }

        // Applying the net change at each instant allows a car to be reused at the exact return time.
        int occupancy = 0;
        int peak = 0;
        for (int change : occupancyChanges.values()) {
            occupancy += change;
            peak = Math.max(peak, occupancy);
        }
        return peak;
    }
}
