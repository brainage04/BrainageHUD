package io.github.brainage04.brainagehud.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.ChatFormatting;
import org.junit.jupiter.api.Test;

class PerformanceHudTest {
    @Test
    void pingColourChangesAtEachLatencyThreshold() {
        assertEquals(ChatFormatting.DARK_GREEN, PerformanceHud.pingColour(49));
        assertEquals(ChatFormatting.GREEN, PerformanceHud.pingColour(50));
        assertEquals(ChatFormatting.GREEN, PerformanceHud.pingColour(99));
        assertEquals(ChatFormatting.YELLOW, PerformanceHud.pingColour(100));
        assertEquals(ChatFormatting.YELLOW, PerformanceHud.pingColour(199));
        assertEquals(ChatFormatting.RED, PerformanceHud.pingColour(200));
        assertEquals(ChatFormatting.RED, PerformanceHud.pingColour(299));
        assertEquals(ChatFormatting.DARK_RED, PerformanceHud.pingColour(300));
    }

    @Test
    void tpsColourDistinguishesHealthyAndLaggingRates() {
        assertEquals(ChatFormatting.DARK_GREEN, PerformanceHud.tpsColour(20));
        assertEquals(ChatFormatting.GREEN, PerformanceHud.tpsColour(19));
        assertEquals(ChatFormatting.GOLD, PerformanceHud.tpsColour(18));
        assertEquals(ChatFormatting.RED, PerformanceHud.tpsColour(15));
        assertEquals(ChatFormatting.DARK_RED, PerformanceHud.tpsColour(10));
    }
}
