package io.github.brainage04.brainagehud.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TickRateTrackerTest {
    private static final long SECOND = 1_000_000_000L;

    @Test
    void needsTwoReportsBeforeItHasARate() {
        final TickRateTracker tracker = new TickRateTracker();

        tracker.record(1000L, 0L, 3);

        assertFalse(tracker.hasRate());
    }

    @Test
    void measuresHowFastTheServerActuallyTicks() {
        final TickRateTracker tracker = new TickRateTracker();

        for (int report = 0; report <= 3; report++) {
            tracker.record(1000L + report * 20L, report * 2L * SECOND, 3);
        }

        assertEquals(10.0D, tracker.ticksPerSecond(), 1e-9);
    }

    @Test
    void weightsIrregularReportsByElapsedTime() {
        final TickRateTracker tracker = new TickRateTracker();

        tracker.record(0L, 0L, 5);
        tracker.record(20L, SECOND, 5);
        // a lagging half second after a full-speed second: averaging the two rates (20 and 10)
        // would give 15, but 25 ticks ran in 1.5 seconds
        tracker.record(25L, SECOND + SECOND / 2, 5);

        assertEquals(25.0D / 1.5D, tracker.ticksPerSecond(), 1e-9);
    }

    @Test
    void forgetsOlderIntervalsWhenTheWindowShrinks() {
        final TickRateTracker tracker = new TickRateTracker();

        for (int report = 0; report <= 10; report++) {
            tracker.record(report * 20L, report * 2L * SECOND, 30);
        }
        tracker.record(220L, 21L * SECOND, 2);
        tracker.record(240L, 22L * SECOND, 2);

        assertEquals(20.0D, tracker.ticksPerSecond(), 1e-9);
    }

    @Test
    void restartsWhenGameTimeGoesBackwards() {
        final TickRateTracker tracker = new TickRateTracker();
        tracker.record(100_000L, 0L, 3);
        tracker.record(100_010L, SECOND, 3);

        tracker.record(500L, 2L * SECOND, 3);
        assertFalse(tracker.hasRate());

        tracker.record(520L, 3L * SECOND, 3);
        assertTrue(tracker.hasRate());
        assertEquals(20.0D, tracker.ticksPerSecond(), 1e-9);
    }

    @Test
    void resetDiscardsThePreviousReport() {
        final TickRateTracker tracker = new TickRateTracker();
        tracker.record(0L, 0L, 3);
        tracker.record(20L, SECOND, 3);

        tracker.reset();
        tracker.record(1_000_000L, 2L * SECOND, 3);

        assertFalse(tracker.hasRate());
    }
}
