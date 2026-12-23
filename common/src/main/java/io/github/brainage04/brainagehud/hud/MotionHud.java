package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.MotionHudConfig;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.SharedConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;

/**
 * How fast the camera entity is moving, from how far it moved over the last tick. Unlike its delta
 * movement, this is what actually happened after collisions, friction and vehicles.
 */
public class MotionHud
        implements IBasicCoreHudElement<MotionHudConfig>, IYieldingHudElement<MotionHudConfig> {
    private static final int WIDEST_METRES_PER_SECOND = -999;
    private static final int WIDEST_METRES_PER_TICK = -99;

    private final OncePerTick<TextList> lines = new OncePerTick<>(this::buildLines);

    @Override
    public TextList getLines() {
        return this.lines.get();
    }

    private TextList buildLines() {
        final Entity entity = Minecraft.getInstance().getCameraEntity();
        if (entity == null) {
            return new TextList();
        }

        final MotionHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);
        final double dx = entity.getX() - entity.xo;
        final double dy = entity.getY() - entity.yo;
        final double dz = entity.getZ() - entity.zo;
        final float tickRate = clientTickRate(entity.level().tickRateManager());

        if (config.showAxes) {
            addSpeed(lines.line("axes"), "Motion X", dx, tickRate, config);
            addSpeed(lines.line("axes"), "Motion Y", dy, tickRate, config);
            addSpeed(lines.line("axes"), "Motion Z", dz, tickRate, config);
        }
        if (config.showHorizontalSpeed) {
            addSpeed(lines.line("speed"), "Speed", Math.sqrt(dx * dx + dz * dz), tickRate, config);
        }

        return lines.build();
    }

    private static void addSpeed(
            final NumberLines.Line line,
            final String label,
            final double blocksPerTick,
            final float tickRate,
            final MotionHudConfig config) {
        line.label(label + ": ")
                .value(
                        metresPerSecond(blocksPerTick, tickRate, config.decimalPlaces),
                        roundDecimalPlaces(WIDEST_METRES_PER_SECOND, config.decimalPlaces))
                .text(" m/s");
        if (config.showBlocksPerTick) {
            line.text(" (")
                    .value(
                            roundDecimalPlaces(blocksPerTick, config.decimalPlaces),
                            roundDecimalPlaces(WIDEST_METRES_PER_TICK, config.decimalPlaces))
                    .text(" m/tick)");
        }
    }

    static String metresPerSecond(
            final double blocksPerTick, final float tickRate, final int decimalPlaces) {
        return roundDecimalPlaces(blocksPerTick * tickRate, decimalPlaces);
    }

    /** The client slows down with {@code /tick rate} but never speeds up or freezes with it. */
    static float clientTickRate(final TickRateManager manager) {
        return manager.runsNormally()
                ? Math.min(SharedConstants.TICKS_PER_SECOND, manager.tickrate())
                : SharedConstants.TICKS_PER_SECOND;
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
    public boolean listsNamesAndValues() {
        return true;
    }

    @Override
    public MotionHudConfig getElementConfig() {
        return getConfig().motionHudConfig;
    }
}
