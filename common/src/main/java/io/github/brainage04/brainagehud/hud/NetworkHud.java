package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.NetworkHudConfig;
import io.github.brainage04.brainagehud.event.ModPacketEvents;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Style;

public class NetworkHud
        implements IBasicCoreHudElement<NetworkHudConfig>, IYieldingHudElement<NetworkHudConfig> {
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

    private final OncePerTick<TextList> lines = new OncePerTick<>(this::buildLines);

    @Override
    public TextList getLines() {
        return this.lines.get();
    }

    private TextList buildLines() {
        final NetworkHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);

        if (config.showPing) {
            final long ping = ModPacketEvents.getPing();
            lines.line("ping")
                    .label("Ping: ")
                    .style(colour(config, pingColour(ping)))
                    .value(Long.toString(ping), WIDEST_PING)
                    .text("ms");
        }

        if (config.showTps) {
            final NumberLines.Line line = lines.line("tps").label("TPS: ");
            final String widest = roundDecimalPlaces(WIDEST_TPS, config.tpsDecimalPlaces);
            if (ModPacketEvents.hasTps()) {
                final double tps = currentTps();
                line.style(colour(config, tpsColour(tps)))
                        .value(roundDecimalPlaces(tps, config.tpsDecimalPlaces), widest);
            } else {
                line.value(NumberLines.MISSING, widest);
            }
        }

        return lines.build();
    }

    private static Style colour(final NetworkHudConfig config, final ChatFormatting colour) {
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
    public NetworkHudConfig getElementConfig() {
        return getConfig().networkHudConfig;
    }
}
