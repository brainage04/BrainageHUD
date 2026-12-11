package io.github.brainage04.brainagehud.event;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.item_log.ItemLogHudConfig;
import io.github.brainage04.brainagehud.util.ItemChangeLog;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Feeds the player's inventory to the Item Log HUD's {@link ItemChangeLog} every client tick. */
public final class ModItemLogEvents {
    /**
     * Ticks after joining, respawning or changing dimension in which the inventory is taken as the
     * starting point, so what the server sends is not logged as a gain. The server sends it within
     * a few ticks.
     */
    static final int SETTLE_TICKS = SharedConstants.TICKS_PER_SECOND / 2;

    /** Every inventory slot including the off hand, then the stack held on the cursor. */
    private static final int CARRIED_SLOT = Inventory.SLOT_OFFHAND + 1;

    private static final ItemChangeLog<Item> LOG =
            new ItemChangeLog<>(
                    CARRIED_SLOT + 1, SETTLE_TICKS, ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES);

    private ModItemLogEvents() {}

    public static ItemChangeLog<Item> log() {
        return LOG;
    }

    public static void onClientTick(final long tick) {
        final LocalPlayer player = Minecraft.getInstance().player;
        final ItemLogHudConfig config = getConfig().itemLogHudConfig;

        if (player == null || !config.coreSettings.enabled) {
            LOG.reset();
            return;
        }

        final Inventory inventory = player.getInventory();
        for (int slot = 0; slot <= Inventory.SLOT_OFFHAND; slot++) {
            setSlot(slot, inventory.getItem(slot));
        }
        setSlot(CARRIED_SLOT, player.containerMenu.getCarried());

        LOG.commit(player, tick, config.fadeSeconds * SharedConstants.TICKS_PER_SECOND);
    }

    private static void setSlot(final int slot, final ItemStack stack) {
        if (stack.isEmpty()) {
            LOG.setSlot(slot, null, 0);
        } else {
            LOG.setSlot(slot, stack.getItem(), stack.getCount());
        }
    }
}
