package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.NetworkHudConfig;
import io.github.brainage04.brainagehud.event.ModPacketEvents;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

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

    @Override
    public TextList getLines() {
        final TextList lines = new TextList();
        final boolean colour = this.getElementConfig().colourValues;

        if (this.getElementConfig().showPing) {
            final long ping = ModPacketEvents.getPing();
            lines.add(line("Ping: ", ping + "ms", WIDEST_PING, colour ? pingColour(ping) : null));
        }

        if (this.getElementConfig().showTps) {
            final int places = this.getElementConfig().tpsDecimalPlaces;
            final String widest = roundDecimalPlaces(WIDEST_TPS, places);
            if (!ModPacketEvents.hasTps()) {
                lines.add(FixedNumbers.missing("TPS: ", widest));
            } else {
                final double tps = currentTps();
                lines.add(
                        line(
                                "TPS: ",
                                roundDecimalPlaces(tps, places),
                                widest,
                                colour ? tpsColour(tps) : null));
            }
        }

        return lines;
    }

    private static Component line(
            final String label,
            final String value,
            final String widestNumber,
            final ChatFormatting colour) {
        final MutableComponent valueText = FixedNumbers.line(value, widestNumber);
        if (colour != null) {
            valueText.withStyle(colour);
        }
        return Component.literal(label).append(valueText);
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
