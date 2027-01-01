package io.github.brainage04.brainagehud.shared;

import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Display inputs for the four comparison clients, not samples from the performance trackers. */
public final class CaptureInputs {
    /** Installed on the client thread by the screenshot scenario only. Normally null. */
    public static CaptureInputs current;

    public final ZonedDateTime now =
            ZonedDateTime.of(2026, 12, 30, 12, 34, 56, 0, ZoneId.of("UTC"));
    public final int fps = 60;
    public final long maxBytes = 4096L << 20;
    public final long usedBytes = 1024L << 20;
    public final int gpuPercent = 45;
    public final double gpuMillis = 7.5;
    public final int cpuPercent = 25;
    public final int ping = 0;
    public final double tps = 20;
    public final int effectTicks = 117 * 20;
}
