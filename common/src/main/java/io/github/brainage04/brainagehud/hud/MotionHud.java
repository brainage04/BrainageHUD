package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.MotionHudConfig;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;

/**
 * How fast the camera entity is moving, from how far it moved over the last tick. Unlike its delta
 * movement, this is what actually happened after collisions, friction and vehicles.
 */
public class MotionHud implements IBasicCoreHudElement<MotionHudConfig> {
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
            lines.add(speed("Motion X", dx, tickRate, config));
            lines.add(speed("Motion Y", dy, tickRate, config));
            lines.add(speed("Motion Z", dz, tickRate, config));
        }
        if (config.showHorizontalSpeed) {
            lines.add(speed("Speed", Math.sqrt(dx * dx + dz * dz), tickRate, config));
        }

        return lines;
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
    public MotionHudConfig getElementConfig() {
        return getConfig().motionHudConfig;
    }
}
