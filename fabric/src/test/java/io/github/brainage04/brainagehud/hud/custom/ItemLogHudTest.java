package io.github.brainage04.brainagehud.hud.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainagehud.TestEnchantments;
import io.github.brainage04.brainagehud.util.ItemChangeLog;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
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
    void lostPickaxeStillGlintsAfterItLeavesTheInventory() {
        final ItemChangeLog<Item> log = new ItemChangeLog<>(1, 0, 1);
        log.setSlot(0, Items.DIAMOND_PICKAXE, 1, true);
        log.commit(this, 0, 100);
        log.setSlot(0, null, 0, false);
        log.commit(this, 1, 100);
        assertTrue(ItemLogHud.icon(log.row(0)).hasFoil());
    }

    @Test
    void deltaShowsItsSignAndCount() {
        assertEquals("+3", ItemLogHud.formatDelta(3));
        assertEquals("-12", ItemLogHud.formatDelta(-12));
    }
}
