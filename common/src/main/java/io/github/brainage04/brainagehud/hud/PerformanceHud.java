package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.PerformanceHudConfig;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.brainagehud.util.TimerUtils;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

public class PerformanceHud implements IBasicCoreHudElement<PerformanceHudConfig> {
    private static final long BYTES_PER_MEBIBYTE = 1_048_576L;
    private static final int USAGE_UPDATE_INTERVAL_MILLIS = 500;
    private static final String WIDEST_PERCENTAGE = "100";
    private static final String WIDEST_FPS = "9999";
    private static final int WIDEST_FRAME_MILLIS = 999;

    private final OncePerTick<TextList> lines = new OncePerTick<>(this::buildLines);

    @Override
    public TextList getLines() {
        return this.lines.get();
    }

    private TextList buildLines() {
        final PerformanceHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);

        if (config.showFps) {
            lines.line("fps")
                    .label("FPS: ")
                    .value(Integer.toString(Minecraft.getInstance().getFps()), WIDEST_FPS);
        }

        if (config.showRamUsage) {
            final Runtime runtime = Runtime.getRuntime();
            final long max = runtime.maxMemory();
            final long used = runtime.totalMemory() - runtime.freeMemory();
            final String maxMebibytes = Long.toString(max / BYTES_PER_MEBIBYTE);

            lines.line("ram")
                    .label("RAM: ")
                    .value(Long.toString(used * MathUtils.PERCENT_SCALE / max), WIDEST_PERCENTAGE)
                    .text("% (")
                    .value(Long.toString(used / BYTES_PER_MEBIBYTE), maxMebibytes)
                    .text("/%sMB)".formatted(maxMebibytes));
        }

        if (config.showGpuUsage) {
            final OptionalLong usage = TimerUtils.getGpuUsage(USAGE_UPDATE_INTERVAL_MILLIS);
            addMeasurement(
                    lines.line("gpu").label("GPU: "),
                    usage.isPresent() ? Long.toString(usage.getAsLong()) : null,
                    WIDEST_PERCENTAGE,
                    "%");
        }

        if (config.showGpuFrameTime) {
            final OptionalDouble frameTime =
                    TimerUtils.getGpuFrameTimeMillis(USAGE_UPDATE_INTERVAL_MILLIS);
            addMeasurement(
                    lines.line("gpuTime").label("GPU Time: "),
                    frameTime.isPresent()
                            ? MathUtils.roundDecimalPlaces(frameTime.getAsDouble(), 1)
                            : null,
                    MathUtils.roundDecimalPlaces(WIDEST_FRAME_MILLIS, 1),
                    " ms");
        }

        if (config.showCpuUsage) {
            addMeasurement(
                    lines.line("cpu").label("CPU: "),
                    Long.toString(TimerUtils.getCpuUsage(USAGE_UPDATE_INTERVAL_MILLIS)),
                    WIDEST_PERCENTAGE,
                    "%");
        }

        return lines.build();
    }

    private static void addMeasurement(
            final NumberLines.Line line,
            final @Nullable String value,
            final String widest,
            final String unit) {
        if (value == null) {
            line.value(NumberLines.MISSING, widest + unit);
        } else {
            line.value(value, widest).text(unit);
        }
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
