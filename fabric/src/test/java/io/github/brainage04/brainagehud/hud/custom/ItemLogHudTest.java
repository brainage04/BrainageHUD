package io.github.brainage04.brainagehud.hud.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainagehud.TestEnchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ItemLogHudTest {
    private static final int OPAQUE = 255;

    @BeforeAll
    static void bootstrapRegistries() {
        TestEnchantments.registry();
    }

    @Test
    void rowIsOpaqueUntilItsLastFadeOutTicks() {
        assertEquals(OPAQUE, ItemLogHud.fadeAlpha(1000));
        assertEquals(OPAQUE, ItemLogHud.fadeAlpha(ItemLogHud.FADE_OUT_TICKS));
    }

    @Test
    void rowFadesLinearlyToNothing() {
        assertEquals(128, ItemLogHud.fadeAlpha(ItemLogHud.FADE_OUT_TICKS / 2.0F));
        assertEquals(0, ItemLogHud.fadeAlpha(0));
        assertEquals(0, ItemLogHud.fadeAlpha(-3));
    }

    @Test
    void deltaShowsItsSignAndCount() {
        assertEquals("+3x", ItemLogHud.formatDelta(3));
        assertEquals("-12x", ItemLogHud.formatDelta(-12));
    }
}
