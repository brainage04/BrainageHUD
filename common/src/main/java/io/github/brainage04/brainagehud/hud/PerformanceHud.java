package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.PerformanceHudConfig;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.brainagehud.util.TimerUtils;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class PerformanceHud implements IBasicCoreHudElement<PerformanceHudConfig> {
    private static final long BYTES_PER_MEBIBYTE = 1_048_576L;
    private static final int USAGE_UPDATE_INTERVAL_MILLIS = 500;
    private static final String WIDEST_FPS = "9999";
    private static final int WIDEST_FRAME_MILLIS = 999;

    @Override
    public TextList getLines() {
        final TextList lines = new TextList();

        if (this.getElementConfig().showFps) {
            lines.add(
                    FixedNumbers.endingIn(
                            this.getElementConfig().coreSettings,
                            Component.literal("FPS: "),
                            Integer.toString(Minecraft.getInstance().getFps()),
                            WIDEST_FPS));
        }

        if (this.getElementConfig().showRamUsage) {
            final long l = Runtime.getRuntime().maxMemory();
            final long m = Runtime.getRuntime().totalMemory();
            final long n = Runtime.getRuntime().freeMemory();
            final long o = m - n;
            final long maxMebibytes = l / BYTES_PER_MEBIBYTE;

            lines.add(
                    FixedNumbers.line(
                            "RAM: %d%% (%d/%dMB)"
                                    .formatted(
                                            o * MathUtils.PERCENT_SCALE / l,
                                            o / BYTES_PER_MEBIBYTE,
                                            maxMebibytes),
                            FixedNumbers.WIDEST_PERCENTAGE,
                            Long.toString(maxMebibytes)));
        }

        if (this.getElementConfig().showGpuUsage) {
            final OptionalLong usage = TimerUtils.getGpuUsage(USAGE_UPDATE_INTERVAL_MILLIS);
            lines.add(
                    usage.isPresent()
                            ? FixedNumbers.line(
                                    "GPU: %d%%".formatted(usage.getAsLong()),
                                    FixedNumbers.WIDEST_PERCENTAGE)
                            : FixedNumbers.missing("GPU: ", FixedNumbers.WIDEST_PERCENTAGE + "%"));
        }

        if (this.getElementConfig().showGpuFrameTime) {
            final OptionalDouble frameTime =
                    TimerUtils.getGpuFrameTimeMillis(USAGE_UPDATE_INTERVAL_MILLIS);
            final String widest = MathUtils.roundDecimalPlaces(WIDEST_FRAME_MILLIS, 1);
            lines.add(
                    frameTime.isPresent()
                            ? FixedNumbers.line(
                                    "GPU Time: %s ms"
                                            .formatted(
                                                    MathUtils.roundDecimalPlaces(
                                                            frameTime.getAsDouble(), 1)),
                                    widest)
                            : FixedNumbers.missing("GPU Time: ", widest + " ms"));
        }

        if (this.getElementConfig().showCpuUsage) {
            lines.add(
                    FixedNumbers.line(
                            "CPU: %d%%"
                                    .formatted(
                                            TimerUtils.getCpuUsage(USAGE_UPDATE_INTERVAL_MILLIS)),
                            FixedNumbers.WIDEST_PERCENTAGE));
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
