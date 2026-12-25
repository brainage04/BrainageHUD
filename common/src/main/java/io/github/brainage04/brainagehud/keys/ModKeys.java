package io.github.brainage04.brainagehud.keys;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.hud.custom.enchant_info.EnchantInfoHudConfig;
import io.github.brainage04.brainagehud.screen.WaypointsScreen;
import io.github.brainage04.brainagehud.util.ChatFeedback;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.brainagehud.waypoint.WaypointActions;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * BrainageHUD's keys, listed under its own category: Create Waypoint and Manage Waypoints (B and U
 * by default, like Xaero's Minimap), Toggle Enchant Info Compact (K) and Inventory Stats (unbound
 * by default).
 */
public final class ModKeys {
    private ModKeys() {}

    public static void initialize() {
        final KeyMapping.Category category = HudRendererLib.getKeyCategory(BrainageHUD.MOD_ID);
        final KeyMapping createWaypoint = key("createWaypoint", InputConstants.KEY_B, category);
        final KeyMapping manageWaypoints = key("manageWaypoints", InputConstants.KEY_U, category);
        final KeyMapping toggleEnchantInfoCompact =
                key("toggleEnchantInfoCompact", InputConstants.KEY_K, category);
        final KeyMapping inventoryStats =
                key("inventoryStats", InputConstants.UNKNOWN.getValue(), category);

        HudRendererLib.platform()
                .registerEndClientTick(
                        minecraft -> {
                            while (createWaypoint.consumeClick()) {
                                WaypointActions.createAtPlayer(null);
                            }
                            while (manageWaypoints.consumeClick()) {
                                minecraft.setScreenAndShow(new WaypointsScreen(null));
                            }
                            while (toggleEnchantInfoCompact.consumeClick()) {
                                toggleEnchantInfoCompact();
                            }
                            while (inventoryStats.consumeClick()) {
                                printInventoryStats(minecraft);
                            }
                        });
    }

    /** Switches the Enchant Info HUD between compact and full lines, and says which one is on. */
    private static void toggleEnchantInfoCompact() {
        final EnchantInfoHudConfig config = ConfigUtils.getConfig().enchantInfoHudConfig;
        config.compactMode = !config.compactMode;
        ConfigUtils.saveConfig();

        ChatFeedback.success(
                Component.literal("Enchant Info compact mode is now ")
                        .append(
                                config.compactMode
                                        ? Component.literal("On").withStyle(ChatFormatting.GREEN)
                                        : Component.literal("Off").withStyle(ChatFormatting.RED))
                        .append("."));
    }

    private static void printInventoryStats(final Minecraft minecraft) {
        final LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }

        final List<ItemStack> slots = InventoryCounter.slots(player);
        if (slots.stream().allMatch(ItemStack::isEmpty)) {
            ChatFeedback.info("Your inventory is empty.");
            return;
        }

        ChatFeedback.heading("Inventory stats:");
        for (int slot = 0; slot < slots.size(); slot++) {
            final ItemStack stack = slots.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            final String where =
                    switch (Inventory.EQUIPMENT_SLOT_MAPPING.get(slot)) {
                        case FEET -> "Feet";
                        case LEGS -> "Legs";
                        case CHEST -> "Chest";
                        case HEAD -> "Head";
                        case OFFHAND -> "Off hand";
                        case null, default -> "Slot " + slot;
                    };
            ChatFeedback.row(
                    where,
                    Component.empty()
                            .append("%d × ".formatted(stack.getCount()))
                            .append(stack.getDisplayName())
                            .append(enchantments(stack, player)));
        }
    }

    private static Component enchantments(final ItemStack stack, final LocalPlayer player) {
        final Item.TooltipContext context = Item.TooltipContext.of(player.level());
        final TooltipDisplay display =
                stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        final List<Component> names = new ArrayList<>();
        // In gray, as most are in the tooltip, they would look like the name of a chat row.
        final Consumer<Component> addValue =
                name -> names.add(name.copy().withStyle(ChatFormatting.WHITE));
        stack.addToTooltip(
                DataComponents.ENCHANTMENTS, context, display, addValue, TooltipFlag.NORMAL);
        stack.addToTooltip(
                DataComponents.STORED_ENCHANTMENTS, context, display, addValue, TooltipFlag.NORMAL);
        return names.isEmpty()
                ? Component.empty()
                : Component.literal(" ")
                        .append(ComponentUtils.formatList(names, Component.literal(", ")));
    }

    private static KeyMapping key(
            final String name, final int keycode, final KeyMapping.Category category) {
        final KeyMapping key =
                new KeyMapping(
                        "key.%s.%s".formatted(BrainageHUD.MOD_ID, name),
                        InputConstants.Type.KEYBOARD,
                        keycode,
                        category);
        HudRendererLib.platform().registerKeyMapping(key);
        return key;
    }
}
