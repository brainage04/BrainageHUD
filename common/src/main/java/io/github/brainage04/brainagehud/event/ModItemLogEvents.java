package io.github.brainage04.brainagehud.event;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.item_log.ItemLogHudConfig;
import io.github.brainage04.brainagehud.util.ItemChangeLog;
import java.util.function.IntFunction;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Feeds the player's inventory to the Item Log HUD's {@link ItemChangeLog} every client tick. */
public final class ModItemLogEvents {
    static final int SETTLE_TICKS = SharedConstants.TICKS_PER_SECOND / 2;

    private static final ItemChangeLog<Item> LOG =
            new ItemChangeLog<>(
                    Inventory.INVENTORY_SIZE + 1,
                    SETTLE_TICKS,
                    ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES);

    private ModItemLogEvents() {}

    public static ItemChangeLog<Item> log() {
        return LOG;
    }

    public static void onClientTick(final long tick) {
        final LocalPlayer player = Minecraft.getInstance().player;
        final ItemLogHudConfig config = getConfig().itemLogHudConfig;

        if (player == null) {
            LOG.reset();
            return;
        }

        final Inventory inventory = player.getInventory();
        record(
                LOG,
                player,
                config.coreSettings.enabled,
                inventory.getContainerSize(),
                inventory::getItem,
                player.containerMenu.getCarried(),
                tick,
                config.fadeSeconds * SharedConstants.TICKS_PER_SECOND);
    }

    /**
     * Takes one snapshot of every container slot, then the stack held on the cursor in the slot
     * after them, or resets the log when there is no {@code context} or the HUD is off.
     */
    static void record(
            final ItemChangeLog<Item> log,
            final @Nullable Object context,
            final boolean enabled,
            final int containerSize,
            final IntFunction<ItemStack> stackAt,
            final ItemStack carried,
            final long tick,
            final int lifetimeTicks) {
        if (context == null || !enabled) {
            log.reset();
            return;
        }

        log.ensureSlots(containerSize + 1);
        for (int slot = 0; slot < containerSize; slot++) {
            setSlot(log, slot, stackAt.apply(slot));
        }
        setSlot(log, containerSize, carried);

        log.commit(context, tick, lifetimeTicks);
    }

    private static void setSlot(
            final ItemChangeLog<Item> log, final int slot, final ItemStack stack) {
        if (stack.isEmpty()) {
            log.setSlot(slot, null, 0);
        } else {
            log.setSlot(slot, stack.getItem(), stack.getCount());
        }
    }
}
