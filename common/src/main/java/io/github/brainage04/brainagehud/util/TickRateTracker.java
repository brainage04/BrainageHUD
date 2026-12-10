package io.github.brainage04.brainagehud.util;

import java.util.ArrayDeque;

/**
 * Estimates the server's ticks per second from the game time it reports.
 *
 * <p>The server sends its game time roughly once a second. Each report is compared with the
 * previous one: the game ticks that elapsed divided by the wall-clock time that elapsed is the rate
 * at which the server is actually ticking. Summing both over a window, rather than averaging
 * per-interval rates, keeps irregularly spaced reports correctly weighted.
 */
public final class TickRateTracker {
    private static final double NANOS_PER_SECOND = 1_000_000_000.0D;

    private record Interval(long ticks, long nanos) {}

    private final ArrayDeque<Interval> intervals = new ArrayDeque<>();
    private long totalTicks;
    private long totalNanos;
    private boolean hasPrevious;
    private long previousGameTime;
    private long previousNanos;

    /**
     * Records a game time report received at {@code nowNanos}, keeping at most {@code maxIntervals}
     * intervals. A game time that goes backwards means a different world, so the history restarts.
     */
    public void record(final long gameTime, final long nowNanos, final int maxIntervals) {
        if (this.hasPrevious) {
            final long ticks = gameTime - this.previousGameTime;
            final long nanos = nowNanos - this.previousNanos;

            if (ticks < 0L || nanos <= 0L) {
                this.clearIntervals();
            } else {
                this.intervals.addLast(new Interval(ticks, nanos));
                this.totalTicks += ticks;
                this.totalNanos += nanos;
            }
        }

        final int limit = Math.max(1, maxIntervals);
        while (this.intervals.size() > limit) {
            final Interval oldest = this.intervals.removeFirst();
            this.totalTicks -= oldest.ticks();
            this.totalNanos -= oldest.nanos();
        }

        this.hasPrevious = true;
        this.previousGameTime = gameTime;
        this.previousNanos = nowNanos;
    }

    public boolean hasRate() {
        return this.totalNanos > 0L;
    }

    public double ticksPerSecond() {
        return this.hasRate() ? this.totalTicks * NANOS_PER_SECOND / this.totalNanos : 0.0D;
    }

    public void reset() {
        this.clearIntervals();
        this.hasPrevious = false;
    }

    private void clearIntervals() {
        this.intervals.clear();
        this.totalTicks = 0L;
        this.totalNanos = 0L;
    }
}
