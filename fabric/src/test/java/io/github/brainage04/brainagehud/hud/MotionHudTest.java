package io.github.brainage04.brainagehud.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainagehud.config.hud.basic.MotionHudConfig;
import java.text.DecimalFormatSymbols;
import net.minecraft.world.TickRateManager;
import org.junit.jupiter.api.Test;

class MotionHudTest {
    private static final char SEPARATOR = DecimalFormatSymbols.getInstance().getDecimalSeparator();

    @Test
    void convertsActualDisplacementToBlocksPerSecond() {
        final MotionHudConfig config = new MotionHudConfig();
        config.decimalPlaces = 2;
        config.showBlocksPerTick = false;

        assertEquals(
                "Motion X: -5" + SEPARATOR + "00 m/s",
                MotionHud.speed("Motion X", -0.25, 20, config));
        assertEquals("Speed: 0" + SEPARATOR + "00 m/s", MotionHud.speed("Speed", 0, 20, config));
    }

    @Test
    void optionalTickValueUsesTheSameDisplacement() {
        final MotionHudConfig config = new MotionHudConfig();
        config.decimalPlaces = 2;
        config.showBlocksPerTick = true;

        assertEquals(
                "Speed: 5" + SEPARATOR + "00 m/s (0" + SEPARATOR + "25 m/tick)",
                MotionHud.speed("Speed", 0.25, 20, config));
    }

    @Test
    void secondsFollowTheRateTheClientTicksAt() {
        final MotionHudConfig config = new MotionHudConfig();
        config.decimalPlaces = 2;
        config.showBlocksPerTick = false;
        final TickRateManager manager = new TickRateManager();

        manager.setTickRate(10);
        assertEquals(10, MotionHud.clientTickRate(manager));
        assertEquals("Speed: 2" + SEPARATOR + "50 m/s", MotionHud.speed("Speed", 0.25, 10, config));

        manager.setTickRate(40);
        assertEquals(20, MotionHud.clientTickRate(manager));

        manager.setTickRate(10);
        manager.setFrozen(true);
        manager.tick();
        assertEquals(20, MotionHud.clientTickRate(manager));
    }
}
