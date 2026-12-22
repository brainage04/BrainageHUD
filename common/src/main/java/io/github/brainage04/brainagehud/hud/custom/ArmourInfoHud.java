package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.custom.armour_info.ArmourInfoHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.EnumDurabilityFormat;
import io.github.brainage04.brainagehud.hud.IYieldingHudElement;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonColors;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class ArmourInfoHud implements IYieldingHudElement<ArmourInfoHudConfig> {
    private static final int MAX_DISPLAYED_ITEMS = 6;
    private static final int ITEM_ICON_SIZE = 16;
    private static final int TEXT_OFFSET_Y = 5;
    private static final int DURABILITY_BAR_OFFSET_Y = 8;

    public static String generateItemInfo(
            final ItemStack itemStack, final ArmourInfoHudConfig settings) {
        return itemName(itemStack, settings) + durability(itemStack, settings);
    }

    private static String itemName(final ItemStack itemStack, final ArmourInfoHudConfig settings) {
        if (!settings.showItemNames) {
            return "";
        }

        final String name = itemStack.getHoverName().getString();
        return itemStack.getMaxDamage() > 0
                        && settings.durabilityFormat != EnumDurabilityFormat.NONE
                ? name + ": "
                : name;
    }

    private static String durability(
            final ItemStack itemStack, final ArmourInfoHudConfig settings) {
        final int maxDurability = itemStack.getMaxDamage();
        if (maxDurability <= 0) {
            return "";
        }

        final int currentDurability = maxDurability - itemStack.getDamageValue();
        return switch (settings.durabilityFormat) {
            case NONE -> "";
            case FIRST_NUMBER -> "%d".formatted(currentDurability);
            case BOTH_NUMBERS -> "%d / %d".formatted(currentDurability, maxDurability);
            case PERCENTAGE ->
                    "%s%%"
                            .formatted(
                                    MathUtils.roundDecimalPlaces(
                                            (double) currentDurability
                                                    / maxDurability
                                                    * MathUtils.PERCENT_SCALE,
                                            settings.durabilityDecimalPlaces));
        };
    }

    private static String widestDurability(
            final ItemStack itemStack, final ArmourInfoHudConfig settings) {
        return settings.durabilityFormat == EnumDurabilityFormat.PERCENTAGE
                ? MathUtils.roundDecimalPlaces(
                        MathUtils.PERCENT_SCALE, settings.durabilityDecimalPlaces)
                : Integer.toString(itemStack.getMaxDamage());
    }

    @Override
    public void render(
            final GuiGraphicsExtractor drawContext, final DeltaTracker renderTickCounter) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        final Font renderer = Minecraft.getInstance().font;
        final ArmourInfoHudConfig config = this.getElementConfig();
        final List<ItemInfo> items = items(player, config, renderer);
        if (items.isEmpty()) {
            HudRenderer.renderElement(renderer, drawContext, NO_LINES, config.coreSettings);
            return;
        }

        final int elementPadding = HudRendererLib.getPadding(config.coreSettings);
        final Size size = size(items, elementPadding);
        final int itemTextOffset = ITEM_ICON_SIZE + elementPadding * 2;
        final int elementWidth = size.width();
        final CustomHudLayout.Origin origin =
                CustomHudLayout.place(
                        drawContext, config.coreSettings, elementWidth, size.leastHeight());
        final int posX = origin.x();
        final int posY = origin.y();

        for (int i = 0; i < items.size(); i++) {
            final ItemInfo item = items.get(i);
            final int contentWidth = itemTextOffset + item.textWidth();
            final int linePosX =
                    HudRenderer.alignContentX(
                            config.coreSettings, posX, elementWidth, contentWidth);
            final int itemPosY = posY + i * (ITEM_ICON_SIZE + elementPadding);
            final int linePosY = itemPosY + TEXT_OFFSET_Y;

            drawContext.item(item.stack(), linePosX, itemPosY);

            if (config.showDurabilityBar
                    && item.stack().getMaxDamage() > 0
                    && item.stack().getDamageValue() > 0) {
                final int barWidth = item.stack().getBarWidth();
                final int barColour = item.stack().getBarColor();
                final int barX = linePosX + 2;
                final int barY = linePosY + DURABILITY_BAR_OFFSET_Y;
                drawContext.fill(
                        RenderPipelines.GUI,
                        barX,
                        barY,
                        barX + Item.MAX_BAR_WIDTH,
                        barY + 2,
                        CommonColors.BLACK);
                drawContext.fill(
                        RenderPipelines.GUI,
                        barX,
                        barY,
                        barX + barWidth,
                        barY + 1,
                        barColour | CommonColors.BLACK);
            }

            drawContext.text(
                    renderer,
                    item.text(),
                    linePosX + itemTextOffset,
                    linePosY,
                    HudRendererLib.getTextColour(config.coreSettings),
                    HudRendererLib.getTextShadows(config.coreSettings));
        }
    }

    private static List<ItemInfo> items(
            final LocalPlayer player, final ArmourInfoHudConfig config, final Font renderer) {
        final List<ItemInfo> items = new ArrayList<>(MAX_DISPLAYED_ITEMS);

        if (config.showOffHand) {
            addItem(items, player.getOffhandItem(), config, renderer);
        }
        if (config.showMainHand) {
            addItem(items, player.getMainHandItem(), config, renderer);
        }
        if (config.showArmour) {
            addItem(items, player.getItemBySlot(EquipmentSlot.HEAD), config, renderer);
            addItem(items, player.getItemBySlot(EquipmentSlot.CHEST), config, renderer);
            addItem(items, player.getItemBySlot(EquipmentSlot.LEGS), config, renderer);
            addItem(items, player.getItemBySlot(EquipmentSlot.FEET), config, renderer);
        }
        return items;
    }

    private static Size size(final List<ItemInfo> items, final int elementPadding) {
        int maxLineWidth = 0;
        for (ItemInfo item : items) {
            maxLineWidth = Math.max(maxLineWidth, item.textWidth());
        }
        return new Size(
                ITEM_ICON_SIZE + elementPadding * 2 + maxLineWidth,
                ITEM_ICON_SIZE * items.size() + elementPadding * Math.max(0, items.size() - 1));
    }

    @Override
    public Size size() {
        final Minecraft minecraft = Minecraft.getInstance();
        final ArmourInfoHudConfig config = this.getElementConfig();
        return minecraft.player == null
                ? new Size(0, 0)
                : size(
                        items(minecraft.player, config, minecraft.font),
                        HudRendererLib.getPadding(config.coreSettings));
    }

    private static void addItem(
            final List<ItemInfo> items,
            final ItemStack stack,
            final ArmourInfoHudConfig config,
            final Font renderer) {
        if (stack.isEmpty()) {
            return;
        }

        final Component text =
                Component.literal(itemName(stack, config))
                        .append(
                                FixedNumbers.line(
                                        durability(stack, config),
                                        widestDurability(stack, config)));
        items.add(new ItemInfo(stack, text, renderer.width(text)));
    }

    private record ItemInfo(ItemStack stack, Component text, int textWidth) {}

    @Override
    public ArmourInfoHudConfig getElementConfig() {
        return getConfig().armourInfoHudConfig;
    }
}
