package io.github.brainage04.brainagehud.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.text.DecimalFormatSymbols;
import net.minecraft.world.TickRateManager;
import org.junit.jupiter.api.Test;

class MotionHudTest {
    private static final char SEPARATOR = DecimalFormatSymbols.getInstance().getDecimalSeparator();

    @Test
    void convertsActualDisplacementToBlocksPerSecond() {
        assertEquals("-5" + SEPARATOR + "00", MotionHud.metresPerSecond(-0.25, 20, 2));
        assertEquals("0" + SEPARATOR + "00", MotionHud.metresPerSecond(0, 20, 2));
        assertEquals("2" + SEPARATOR + "50", MotionHud.metresPerSecond(0.25, 10, 2));
    }

    @Test
    void secondsFollowTheRateTheClientTicksAt() {
        final TickRateManager manager = new TickRateManager();

        manager.setTickRate(10);
        assertEquals(10, MotionHud.clientTickRate(manager));

        manager.setTickRate(40);
        assertEquals(20, MotionHud.clientTickRate(manager));

        manager.setTickRate(10);
        manager.setFrozen(true);
        manager.tick();
        assertEquals(20, MotionHud.clientTickRate(manager));
    }
}
