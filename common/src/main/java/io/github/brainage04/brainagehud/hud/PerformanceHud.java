package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.PerformanceHudConfig;
import io.github.brainage04.brainagehud.event.ModPacketEvents;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.brainagehud.util.TimerUtils;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

public class PerformanceHud
        implements IBasicCoreHudElement<PerformanceHudConfig>,
                IYieldingHudElement<PerformanceHudConfig> {
    private static final long BYTES_PER_MEBIBYTE = 1_048_576L;
    private static final int USAGE_UPDATE_INTERVAL_MILLIS = 500;
    private static final long EXCELLENT_PING_LIMIT_MILLIS = 50L;
    private static final long GOOD_PING_LIMIT_MILLIS = 100L;
    private static final long MODERATE_PING_LIMIT_MILLIS = 200L;
    private static final long HIGH_PING_LIMIT_MILLIS = 300L;
    private static final double EXCELLENT_TPS_THRESHOLD = 19.0D;
    private static final double GOOD_TPS_THRESHOLD = 18.0D;
    private static final double MODERATE_TPS_THRESHOLD = 15.0D;
    private static final double LOW_TPS_THRESHOLD = 10.0D;
    private static final String WIDEST_PING = "9999";
    private static final int WIDEST_TPS = 20;
    private static final String MEASUREMENTS = "measurements";
    private static final String WIDEST_PERCENTAGE = "100";
    private static final String WIDEST_FPS = "9999";
    private static final int WIDEST_FRAME_MILLIS = 999;

    @Override
    public TextList getLines() {
        final PerformanceHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);

        if (config.showFps) {
            lines.line(MEASUREMENTS)
                    .label("FPS: ")
                    .value(Integer.toString(Minecraft.getInstance().getFps()), WIDEST_FPS);
        }

        if (config.showPing) {
            final long ping = ModPacketEvents.getPing();
            lines.line(MEASUREMENTS)
                    .label("Ping: ")
                    .style(colour(config, pingColour(ping)))
                    .value(Long.toString(ping), WIDEST_PING)
                    .text("ms");
        }

        if (config.showTps) {
            final NumberLines.Line line = lines.line(MEASUREMENTS).label("TPS: ");
            final String widest = roundDecimalPlaces(WIDEST_TPS, config.tpsDecimalPlaces);
            if (ModPacketEvents.hasTps()) {
                final double tps = currentTps();
                line.style(colour(config, tpsColour(tps)))
                        .value(roundDecimalPlaces(tps, config.tpsDecimalPlaces), widest);
            } else {
                line.value(NumberLines.MISSING, widest);
            }
        }

        if (config.showRamUsage) {
            final Runtime runtime = Runtime.getRuntime();
            final long max = runtime.maxMemory();
            final long used = runtime.totalMemory() - runtime.freeMemory();
            final String maxMebibytes = Long.toString(max / BYTES_PER_MEBIBYTE);

            lines.line(MEASUREMENTS)
                    .label("RAM: ")
                    .value(Long.toString(used * MathUtils.PERCENT_SCALE / max), WIDEST_PERCENTAGE)
                    .text("% (")
                    .value(Long.toString(used / BYTES_PER_MEBIBYTE), maxMebibytes)
                    .text("/%sMB)".formatted(maxMebibytes));
        }

        if (config.showGpuUsage) {
            final OptionalLong usage = TimerUtils.getGpuUsage(USAGE_UPDATE_INTERVAL_MILLIS);
            addMeasurement(
                    lines,
                    "GPU: ",
                    usage.isPresent() ? Long.toString(usage.getAsLong()) : null,
                    WIDEST_PERCENTAGE,
                    "%");
        }

        if (config.showGpuFrameTime) {
            final OptionalDouble frameTime =
                    TimerUtils.getGpuFrameTimeMillis(USAGE_UPDATE_INTERVAL_MILLIS);
            addMeasurement(
                    lines,
                    "GPU Time: ",
                    frameTime.isPresent()
                            ? MathUtils.roundDecimalPlaces(frameTime.getAsDouble(), 1)
                            : null,
                    MathUtils.roundDecimalPlaces(WIDEST_FRAME_MILLIS, 1),
                    " ms");
        }

        if (config.showCpuUsage) {
            addMeasurement(
                    lines,
                    "CPU: ",
                    Long.toString(TimerUtils.getCpuUsage(USAGE_UPDATE_INTERVAL_MILLIS)),
                    WIDEST_PERCENTAGE,
                    "%");
        }

        return lines.build();
    }

    private static void addMeasurement(
            final NumberLines lines,
            final String label,
            final @Nullable String value,
            final String widest,
            final String unit) {
        final NumberLines.Line line = lines.line(MEASUREMENTS).label(label);
        if (value == null) {
            line.value(NumberLines.MISSING, widest + unit);
        } else {
            line.value(value, widest).text(unit);
        }
    }

    private static Style colour(final PerformanceHudConfig config, final ChatFormatting colour) {
        return config.colourValues ? Style.EMPTY.applyFormat(colour) : Style.EMPTY;
    }

    static ChatFormatting pingColour(final long ping) {
        if (ping < EXCELLENT_PING_LIMIT_MILLIS) {
            return ChatFormatting.DARK_GREEN;
        }
        if (ping < GOOD_PING_LIMIT_MILLIS) {
            return ChatFormatting.GREEN;
        }
        if (ping < MODERATE_PING_LIMIT_MILLIS) {
            return ChatFormatting.YELLOW;
        }
        if (ping < HIGH_PING_LIMIT_MILLIS) {
            return ChatFormatting.RED;
        }
        return ChatFormatting.DARK_RED;
    }

    static ChatFormatting tpsColour(final double tps) {
        if (tps > EXCELLENT_TPS_THRESHOLD) {
            return ChatFormatting.DARK_GREEN;
        }
        if (tps > GOOD_TPS_THRESHOLD) {
            return ChatFormatting.GREEN;
        }
        if (tps > MODERATE_TPS_THRESHOLD) {
            return ChatFormatting.GOLD;
        }
        if (tps > LOW_TPS_THRESHOLD) {
            return ChatFormatting.RED;
        }
        return ChatFormatting.DARK_RED;
    }

    private static double currentTps() {
        // network jitter can make a healthy server appear to tick slightly faster than its target
        double tps = ModPacketEvents.getTps();
        final ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            tps = Math.min(tps, level.tickRateManager().tickrate());
        }
        return tps;
    }

    public static boolean isGpuProfilingEnabled() {
        final PerformanceHudConfig config = getConfig().performanceHudConfig;
        return config.coreSettings.enabled && (config.showGpuUsage || config.showGpuFrameTime);
    }

    @Override
    public Size size() {
        final TextList lines = this.getLines();
        return HudSpace.textSize(this.getElementConfig().coreSettings, lines, lines.size());
    }

    @Override
    public void extractRenderState(
            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
        IYieldingHudElement.super.extractRenderState(graphics, deltaTracker);
    }

    @Override
    public PerformanceHudConfig getElementConfig() {
        return getConfig().performanceHudConfig;
    }
}
