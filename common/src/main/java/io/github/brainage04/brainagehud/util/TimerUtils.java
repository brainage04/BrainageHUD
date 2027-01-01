package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.mixin.MinecraftMixin;
import io.github.brainage04.brainagehud.shared.HudNumbers;
import java.time.Duration;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;

public class TimerUtils {
    private static final long NANOS_PER_MILLISECOND = 1_000_000L;
    private static double gpuUsage = 0;
    private static long gpuTimeNanos = 0;
    private static long gpuLastUpdated = System.currentTimeMillis();

    private static long cpuUsage = 0;
    private static long cpuLastUpdated = System.currentTimeMillis();
    private static long cpuTimeNanos = getProcessCpuTimeNanos();

    public static OptionalLong getGpuUsage(final int millisecondsBetweenUpdates) {
        updateGpu(millisecondsBetweenUpdates);
        return gpuTimeNanos == 0 ? OptionalLong.empty() : OptionalLong.of((long) gpuUsage);
    }

    public static OptionalDouble getGpuFrameTimeMillis(final int millisecondsBetweenUpdates) {
        updateGpu(millisecondsBetweenUpdates);
        return gpuTimeNanos == 0
                ? OptionalDouble.empty()
                : OptionalDouble.of(gpuTimeNanos / (double) NANOS_PER_MILLISECOND);
    }

    /**
     * Reads the timer query behind the F3 GPU utilization, which the game divides by the frame time
     * to get that utilization. It averages the GPU time of the last few frames, and reads 0 until a
     * frame has been measured.
     */
    private static void updateGpu(final int millisecondsBetweenUpdates) {
        final long now = System.currentTimeMillis();
        if (now - gpuLastUpdated > millisecondsBetweenUpdates) {
            final Minecraft minecraft = Minecraft.getInstance();
            gpuUsage = minecraft.getGpuUtilization();
            gpuTimeNanos = ((MinecraftMixin) minecraft).brainagehud$getTimerQuery().get();
            gpuLastUpdated = now;
        }
    }

    public static long getCpuUsage(final int millisecondsBetweenUpdates) {
        final long now = System.currentTimeMillis();
        if (now - cpuLastUpdated > millisecondsBetweenUpdates) {
            final long currentCpuTimeNanos = getProcessCpuTimeNanos();
            final long elapsedNanos = (now - cpuLastUpdated) * NANOS_PER_MILLISECOND;
            cpuUsage =
                    (currentCpuTimeNanos - cpuTimeNanos)
                            * HudNumbers.PERCENT_SCALE
                            / (elapsedNanos * Runtime.getRuntime().availableProcessors());
            cpuTimeNanos = currentCpuTimeNanos;
            cpuLastUpdated = now;
        }

        return cpuUsage;
    }

    private static long getProcessCpuTimeNanos() {
        return ProcessHandle.current().info().totalCpuDuration().map(Duration::toNanos).orElse(0L);
    }
}
