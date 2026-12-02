package io.github.brainage04.brainagehud.util;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;

/**
 * The mean of the most recent samples. Methods are synchronized because samples may arrive on the
 * network thread while the render thread reads the mean.
 */
public final class RollingAverage {
    private final LongArrayFIFOQueue samples = new LongArrayFIFOQueue();
    private long sum;

    public synchronized void add(final long sample, final int maxSamples) {
        this.samples.enqueue(sample);
        this.sum += sample;

        final int limit = Math.max(1, maxSamples);
        while (this.samples.size() > limit) {
            this.sum -= this.samples.dequeueLong();
        }
    }

    public synchronized long mean() {
        return this.samples.isEmpty() ? 0L : Math.round((double) this.sum / this.samples.size());
    }

    public synchronized void clear() {
        this.samples.clear();
        this.sum = 0L;
    }
}
