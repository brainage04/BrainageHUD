package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.MotionHudConfig;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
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

    @Override
    public TextList getLines() {
        final TextList lines = new TextList();
        final Entity entity = Minecraft.getInstance().getCameraEntity();
        if (entity == null) {
            return lines;
        }

        final MotionHudConfig config = this.getElementConfig();
        final double dx = entity.getX() - entity.xo;
        final double dy = entity.getY() - entity.yo;
        final double dz = entity.getZ() - entity.zo;
        final float tickRate = clientTickRate(entity.level().tickRateManager());

        if (config.showAxes) {
            addSpeed(lines, "Motion X", dx, tickRate, config);
            addSpeed(lines, "Motion Y", dy, tickRate, config);
            addSpeed(lines, "Motion Z", dz, tickRate, config);
        }
        if (config.showHorizontalSpeed) {
            addSpeed(lines, "Speed", Math.sqrt(dx * dx + dz * dz), tickRate, config);
        }

        return lines;
    }

    private static void addSpeed(
            final TextList lines,
            final String label,
            final double blocksPerTick,
            final float tickRate,
            final MotionHudConfig config) {
        lines.add(
                FixedNumbers.line(
                        speed(label, blocksPerTick, tickRate, config),
                        roundDecimalPlaces(WIDEST_METRES_PER_SECOND, config.decimalPlaces),
                        roundDecimalPlaces(WIDEST_METRES_PER_TICK, config.decimalPlaces)));
    }

    /** The client slows down with {@code /tick rate} but never speeds up or freezes with it. */
    static float clientTickRate(final TickRateManager manager) {
        return manager.runsNormally()
                ? Math.min(SharedConstants.TICKS_PER_SECOND, manager.tickrate())
                : SharedConstants.TICKS_PER_SECOND;
    }

    static String speed(
            final String label,
            final double blocksPerTick,
            final float tickRate,
            final MotionHudConfig config) {
        String line =
                "%s: %s m/s"
                        .formatted(
                                label,
                                roundDecimalPlaces(blocksPerTick * tickRate, config.decimalPlaces));
        if (config.showBlocksPerTick) {
            line +=
                    " (%s m/tick)"
                            .formatted(roundDecimalPlaces(blocksPerTick, config.decimalPlaces));
        }
        return line;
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
    public MotionHudConfig getElementConfig() {
        return getConfig().motionHudConfig;
    }
}
