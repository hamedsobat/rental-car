package com.hamedsobat.carrental.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RentalPolicyTest {
    private static final Instant NOW = Instant.parse("2030-01-01T10:00:00Z");

    @ParameterizedTest
    @ValueSource(ints = {0, 366})
    void rejectsRentalLengthsOutsideTheBookingLimit(int days) {
        assertThrows(IllegalArgumentException.class, () -> RentalPolicy.createPeriod(NOW, days));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 365})
    void acceptsRentalLengthsAtBothBoundaries(int days) {
        assertEquals(NOW.plus(days, ChronoUnit.DAYS), RentalPolicy.createPeriod(NOW, days).end());
    }

    @Test
    void acceptsMicrosecondPrecisionAndRejectsRoundingSensitiveTimestamps() {
        Instant exactMicrosecond = NOW.plusNanos(1_000);

        assertDoesNotThrow(() -> RentalPolicy.createPeriod(exactMicrosecond, 1));
        assertThrows(IllegalArgumentException.class, () -> RentalPolicy.createPeriod(exactMicrosecond.plusNanos(1), 1));
    }

    @Test
    void newPickupHorizonIncludesItsEndpoints() {
        Instant horizon = NOW.plus(730, ChronoUnit.DAYS);
        assertDoesNotThrow(() -> RentalPolicy.validateNewPickup(NOW, NOW));
        assertDoesNotThrow(() -> RentalPolicy.validateNewPickup(horizon, NOW));
        assertThrows(IllegalArgumentException.class, () -> RentalPolicy.validateNewPickup(NOW.minusNanos(1), NOW));
        assertThrows(IllegalArgumentException.class, () -> RentalPolicy.validateNewPickup(horizon.plusNanos(1), NOW));
    }

    @Test
    void searchAllowsOneDayOfClockAndTimezoneTolerance() {
        Instant earliest = NOW.minus(1, ChronoUnit.DAYS);
        Instant latest = NOW.plus(730, ChronoUnit.DAYS);
        assertDoesNotThrow(() -> RentalPolicy.validateSearchPickup(earliest, NOW));
        assertDoesNotThrow(() -> RentalPolicy.validateSearchPickup(latest, NOW));
        assertThrows(IllegalArgumentException.class, () -> RentalPolicy.validateSearchPickup(earliest.minusNanos(1), NOW));
        assertThrows(IllegalArgumentException.class, () -> RentalPolicy.validateSearchPickup(latest.plusNanos(1), NOW));
    }
}
