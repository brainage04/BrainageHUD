package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.PerformanceHudConfig;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.brainagehud.util.TimerUtils;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;

public class PerformanceHud implements IBasicCoreHudElement<PerformanceHudConfig> {
    private static final long BYTES_PER_MEBIBYTE = 1_048_576L;
    private static final int USAGE_UPDATE_INTERVAL_MILLIS = 500;

    @Override
    public TextList getLines() {
        final TextList lines = new TextList();

        if (this.getElementConfig().showFps) {
            lines.add("%d FPS".formatted(Minecraft.getInstance().getFps()));
        }

        if (this.getElementConfig().showRamUsage) {
            final long l = Runtime.getRuntime().maxMemory();
            final long m = Runtime.getRuntime().totalMemory();
            final long n = Runtime.getRuntime().freeMemory();
            final long o = m - n;

            lines.add(
                    "RAM: %d%% (%d/%dMB)"
                            .formatted(
                                    o * MathUtils.PERCENT_SCALE / l,
                                    o / BYTES_PER_MEBIBYTE,
                                    l / BYTES_PER_MEBIBYTE));
        }

        if (this.getElementConfig().showGpuUsage) {
            final OptionalLong usage = TimerUtils.getGpuUsage(USAGE_UPDATE_INTERVAL_MILLIS);
            lines.add(usage.isPresent() ? "GPU: %d%%".formatted(usage.getAsLong()) : "GPU: -");
        }

        if (this.getElementConfig().showGpuFrameTime) {
            final OptionalDouble frameTime =
                    TimerUtils.getGpuFrameTimeMillis(USAGE_UPDATE_INTERVAL_MILLIS);
            lines.add(
                    frameTime.isPresent()
                            ? "GPU Time: %s ms"
                                    .formatted(
                                            MathUtils.roundDecimalPlaces(
                                                    frameTime.getAsDouble(), 1))
                            : "GPU Time: -");
        }

        if (this.getElementConfig().showCpuUsage) {
            lines.add("CPU: %d%%".formatted(TimerUtils.getCpuUsage(USAGE_UPDATE_INTERVAL_MILLIS)));
        }

        return lines;
    }

    public static boolean isGpuProfilingEnabled() {
        final PerformanceHudConfig config = getConfig().performanceHudConfig;
        return config.coreSettings.enabled && (config.showGpuUsage || config.showGpuFrameTime);
    }

    @Override
    public PerformanceHudConfig getElementConfig() {
        return getConfig().performanceHudConfig;
    }
}
