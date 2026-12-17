package com.hamedsobat.carrental.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RentalPeriodTest {
    private static final Instant START = Instant.parse("2030-01-01T10:00:00Z");

    @ParameterizedTest
    @CsvSource(useHeadersInDisplayName = true, textBlock = """
            firstPickup, firstReturn, secondPickup, secondReturn, overlaps
            0,           2,           1,            3,            true
            0,           4,           1,            2,            true
            0,           2,           0,            2,            true
            0,           1,           1,            2,            false
            0,           1,           2,            3,            false
            """)
    void definesOverlapForHalfOpenIntervals(int firstStart, int firstEnd,
                                           int secondStart, int secondEnd, boolean expected) {
        var first = new RentalPeriod(day(firstStart), day(firstEnd));
        var second = new RentalPeriod(day(secondStart), day(secondEnd));

        assertAll(
                () -> assertEquals(expected, first.overlaps(second)),
                () -> assertEquals(expected, second.overlaps(first))
        );
    }

    @Test
    void rejectsEmptyReversedAndMissingEndpoints() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> new RentalPeriod(START, START)),
                () -> assertThrows(IllegalArgumentException.class, () -> new RentalPeriod(day(1), START)),
                () -> assertThrows(IllegalArgumentException.class, () -> new RentalPeriod(null, day(1))),
                () -> assertThrows(IllegalArgumentException.class, () -> new RentalPeriod(START, null))
        );
    }

    @Test
    void usesTwentyFourElapsedHoursAcrossADaylightSavingTransition() {
        var localStart = ZonedDateTime.of(2026, 3, 28, 10, 0, 0, 0, ZoneId.of("Europe/Warsaw"));

        RentalPeriod period = RentalPeriod.startingAt(localStart.toInstant(), 1);

        assertEquals(Duration.ofHours(24), Duration.between(period.start(), period.end()));
        assertEquals(localStart.plusDays(1).plusHours(1).toInstant(), period.end());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveDurations(int days) {
        assertThrows(IllegalArgumentException.class, () -> RentalPeriod.startingAt(START, days));
    }

    @Test
    void rejectsMissingStartAndAnUnrepresentableEnd() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> RentalPeriod.startingAt(null, 1)),
                () -> assertThrows(IllegalArgumentException.class, () -> RentalPeriod.startingAt(Instant.MAX, 1))
        );
    }

    @Test
    void detectsEvenOneNanosecondOfOverlap() {
        var first = RentalPeriod.startingAt(START, 1);
        var overlapping = RentalPeriod.startingAt(day(1).minusNanos(1), 1);
        var adjacent = RentalPeriod.startingAt(day(1), 1);

        assertTrue(first.overlaps(overlapping));
        assertFalse(first.overlaps(adjacent));
    }

    private static Instant day(int offset) {
        return START.plus(offset, ChronoUnit.DAYS);
    }
}
