package com.hamedsobat.carrental.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static java.time.temporal.ChronoUnit.HOURS;
import static org.assertj.core.api.Assertions.assertThat;

class AvailabilityCalculatorTest {
    private static final Instant ORIGIN = Instant.parse("2030-01-01T10:00:00Z");

    @Test
    void peakOccupancyMatchesHourlyCountsRegardlessOfInputOrder() {
        var random = new Random(20261216L);
        for (int scenario = 0; scenario < 500; scenario++) {
            var reservations = new ArrayList<RentalPeriod>();
            for (int booking = 0; booking < 30; booking++) {
                reservations.add(periodStartingAt(random.nextInt(48) - 12, random));
            }
            RentalPeriod requested = periodStartingAt(random.nextInt(24), random);
            int expected = peakHourlyOccupancy(reservations, requested);

            assertThat(AvailabilityCalculator.peakOccupancy(reservations, requested))
                    .as("Scenario %s", scenario).isEqualTo(expected);
            Collections.shuffle(reservations, random);
            assertThat(AvailabilityCalculator.peakOccupancy(reservations, requested))
                    .as("Shuffled scenario %s", scenario).isEqualTo(expected);
        }
    }

    private static RentalPeriod periodStartingAt(int hoursFromOrigin, Random random) {
        Instant start = ORIGIN.plus(hoursFromOrigin, HOURS);
        return new RentalPeriod(start, start.plus(1 + random.nextInt(12), HOURS));
    }

    private static int peakHourlyOccupancy(List<RentalPeriod> reservations, RentalPeriod requested) {
        int peak = 0;
        // Every generated boundary falls on an hour.
        for (Instant hour = requested.start(); hour.isBefore(requested.end()); hour = hour.plus(1, HOURS)) {
            int occupied = 0;
            for (RentalPeriod reservation : reservations) {
                if (!hour.isBefore(reservation.start()) && hour.isBefore(reservation.end())) {
                    occupied++;
                }
            }
            peak = Math.max(peak, occupied);
        }
        return peak;
    }
}
