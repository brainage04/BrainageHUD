package io.github.brainage04.brainagehud.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.TickRateManager;
import org.junit.jupiter.api.Test;

class MotionHudTest {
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
