package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.PerformanceHudConfig;
import io.github.brainage04.brainagehud.shared.CaptureInputs;
import io.github.brainage04.brainagehud.shared.HudNumbers;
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

    @Override
    public TextList getLines() {
        final PerformanceHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);
        final CaptureInputs capture = CaptureInputs.current;

        if (config.showFps) {
            final int fps = capture == null ? Minecraft.getInstance().getFps() : capture.fps;
            lines.line("fps").label("FPS: ").value(Integer.toString(fps), WIDEST_FPS);
        }

        if (config.showRamUsage) {
            final Runtime runtime = Runtime.getRuntime();
            final long max = capture == null ? runtime.maxMemory() : capture.maxBytes;
            final long used =
                    capture == null
                            ? runtime.totalMemory() - runtime.freeMemory()
                            : capture.usedBytes;
            final String maxMebibytes = Long.toString(max / BYTES_PER_MEBIBYTE);

            lines.line("ram")
                    .label("RAM: ")
                    .value(Long.toString(used * HudNumbers.PERCENT_SCALE / max), WIDEST_PERCENTAGE)
                    .text("% (")
                    .value(Long.toString(used / BYTES_PER_MEBIBYTE), maxMebibytes)
                    .text("/%sMB)".formatted(maxMebibytes));
        }

        if (config.showGpuUsage) {
            final OptionalLong usage =
                    capture == null
                            ? TimerUtils.getGpuUsage(USAGE_UPDATE_INTERVAL_MILLIS)
                            : OptionalLong.of(capture.gpuPercent);
            addMeasurement(
                    lines.line("gpu").label("GPU: "),
                    usage.isPresent() ? Long.toString(usage.getAsLong()) : null,
                    WIDEST_PERCENTAGE,
                    "%");
        }

        if (config.showGpuFrameTime) {
            final OptionalDouble frameTime =
                    capture == null
                            ? TimerUtils.getGpuFrameTimeMillis(USAGE_UPDATE_INTERVAL_MILLIS)
                            : OptionalDouble.of(capture.gpuMillis);
            addMeasurement(
                    lines.line("gpuTime").label("GPU Time: "),
                    frameTime.isPresent() ? HudNumbers.format(frameTime.getAsDouble(), 1) : null,
                    HudNumbers.format(WIDEST_FRAME_MILLIS, 1),
                    " ms");
        }

        if (config.showCpuUsage) {
            final long cpu =
                    capture == null
                            ? TimerUtils.getCpuUsage(USAGE_UPDATE_INTERVAL_MILLIS)
                            : capture.cpuPercent;
            addMeasurement(
                    lines.line("cpu").label("CPU: "), Long.toString(cpu), WIDEST_PERCENTAGE, "%");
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
    public boolean listsNamesAndValues() {
        return true;
    }

    @Override
    public int leaveOutOrder() {
        return 2;
    }

    @Override
    public PerformanceHudConfig getElementConfig() {
        return getConfig().performanceHudConfig;
    }
}
