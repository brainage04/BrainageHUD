package io.github.brainage04.brainagehud.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainagehud.TestEnchantments;
import io.github.brainage04.brainagehud.util.ItemChangeLog;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ModItemLogEventsTest {
    private static final int LIFETIME = 100;
    private static final int PLAYER_SLOTS = 41;
    private static final int WITH_BODY_AND_SADDLE = 43;
    private static final Object PLAYER = new Object();

    private final ItemChangeLog<Item> log =
            new ItemChangeLog<>(1, ModItemLogEvents.SETTLE_TICKS, 3);
    private long tick;

    @BeforeAll
    static void bootstrapRegistries() {
        TestEnchantments.registry();
    }

    private void record(
            final Object context,
            final boolean enabled,
            final int size,
            final ItemStack carried,
            final ItemStack... stacks) {
        final SimpleContainer inventory = new SimpleContainer(size);
        for (int i = 0; i < stacks.length; i++) {
            if (stacks[i] != null) {
                inventory.setItem(i, stacks[i]);
            }
        }
        ModItemLogEvents.record(
                this.log, context, enabled, inventory, carried, this.tick++, LIFETIME);
    }

    private void settle(final int size, final ItemStack carried, final ItemStack... stacks) {
        for (int i = 0; i <= ModItemLogEvents.SETTLE_TICKS; i++) {
            this.record(PLAYER, true, size, carried, stacks);
        }
    }

    private static ItemStack apples(final int count) {
        return new ItemStack(Items.APPLE, count);
    }

    @Test
    void gainIsLoggedOnceTheInventoryHasSettled() {
        this.settle(PLAYER_SLOTS, ItemStack.EMPTY, apples(1));
        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, apples(4));

        assertEquals(1, this.log.size());
        assertEquals(3, this.log.row(0).delta());
        assertEquals(Items.APPLE, this.log.row(0).item());
    }

    @Test
    void aPlainToolAndAnEnchantedToolDoNotBorrowEachOthersGlint() {
        final ItemStack plain = new ItemStack(Items.DIAMOND_PICKAXE);
        final ItemStack enchanted = plain.copy();
        enchanted.enchant(TestEnchantments.enchantment("unbreaking"), 1);
        this.settle(PLAYER_SLOTS, ItemStack.EMPTY, plain);
        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, plain, enchanted);
        assertTrue(this.log.row(0).hasFoil());
        this.record(PLAYER, true, PLAYER_SLOTS, enchanted, plain);
        assertEquals(1, this.log.row(0).delta());
        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, plain);
        assertEquals(0, this.log.size());
        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, enchanted);
        assertEquals(0, this.log.size());
        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, enchanted, plain);
        assertFalse(this.log.row(0).hasFoil());
    }

    @Test
    void noPlayerResetsSoTheNextInventoryIsABaselineNotAGain() {
        this.settle(PLAYER_SLOTS, ItemStack.EMPTY, apples(1));
        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, apples(4));
        this.record(null, true, PLAYER_SLOTS, ItemStack.EMPTY);
        assertEquals(0, this.log.size());

        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, apples(9));
        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, apples(9));

        assertEquals(0, this.log.size());
    }

    @Test
    void disabledHudResetsAndRecordsNothing() {
        this.settle(PLAYER_SLOTS, ItemStack.EMPTY, apples(1));
        this.record(PLAYER, false, PLAYER_SLOTS, ItemStack.EMPTY, apples(4));

        assertEquals(0, this.log.size());
    }

    @Test
    void stackOnTheCursorStillCountsAsOwned() {
        this.settle(PLAYER_SLOTS, ItemStack.EMPTY, apples(5));
        this.record(PLAYER, true, PLAYER_SLOTS, apples(5));
        assertEquals(0, this.log.size());

        this.record(PLAYER, true, PLAYER_SLOTS, ItemStack.EMPTY, apples(5));
        assertEquals(0, this.log.size());
    }

    @Test
    void itemMovingIntoBodyOrSaddleSlotsIsNotAChange() {
        this.settle(PLAYER_SLOTS, ItemStack.EMPTY, null, null, null, apples(2));

        final ItemStack[] moved = new ItemStack[WITH_BODY_AND_SADDLE];
        moved[WITH_BODY_AND_SADDLE - 1] = apples(2);
        this.record(PLAYER, true, WITH_BODY_AND_SADDLE, ItemStack.EMPTY, moved);

        assertEquals(0, this.log.size());
    }
}
