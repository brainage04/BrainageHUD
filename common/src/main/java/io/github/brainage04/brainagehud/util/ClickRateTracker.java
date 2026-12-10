package io.github.brainage04.brainagehud.util;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;

public final class ClickRateTracker {
    private static final long WINDOW_MILLIS = 1000L;

    private final LongArrayFIFOQueue clickTimes = new LongArrayFIFOQueue();

    public void recordClick(final long nowMillis) {
        this.clickTimes.enqueue(nowMillis);
        this.expire(nowMillis);
    }

    public int clicksPerSecond(final long nowMillis) {
        this.expire(nowMillis);
        return this.clickTimes.size();
    }

    private void expire(final long nowMillis) {
        while (!this.clickTimes.isEmpty()
                && nowMillis - this.clickTimes.firstLong() >= WINDOW_MILLIS) {
            this.clickTimes.dequeueLong();
        }
    }
}
