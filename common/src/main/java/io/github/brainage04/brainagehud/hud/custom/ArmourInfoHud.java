package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.custom.armour_info.ArmourInfoHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.EnumDurabilityFormat;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.CoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.CommonColors;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public class ArmourInfoHud implements CoreHudElement<ArmourInfoHudConfig> {
    private static final int MAX_DISPLAYED_ITEMS = 6;
    private static final int ITEM_ICON_SIZE = 16;
    private static final int TEXT_OFFSET_Y = 5;
    private static final int DURABILITY_BAR_OFFSET_Y = 8;
    private static final int DURABILITY_BAR_MAX_WIDTH = 13;

    public static String generateItemInfo(
            final ItemStack itemStack, final ArmourInfoHudConfig settings) {
        String itemString = "";

        if (settings.showItemNames) {
            itemString += "%s".formatted(itemStack.getHoverName().getString());
        }

        if (itemStack.getMaxDamage() > 0) {
            if (settings.showItemNames && settings.durabilityFormat != EnumDurabilityFormat.NONE) {
                itemString += ": ";
            }

            final int currentDurability = itemStack.getMaxDamage() - itemStack.getDamageValue();

            itemString +=
                    switch (settings.durabilityFormat) {
                        case NONE -> "";
                        case FIRST_NUMBER -> "%d".formatted(currentDurability);
                        case BOTH_NUMBERS ->
                                "%d / %d".formatted(currentDurability, itemStack.getMaxDamage());
                        case PERCENTAGE ->
                                "%s%%"
                                        .formatted(
                                                MathUtils.roundDecimalPlaces(
                                                        (double) currentDurability
                                                                / itemStack.getMaxDamage()
                                                                * MathUtils.PERCENT_SCALE,
                                                        settings.durabilityDecimalPlaces));
                    };
        }

        return itemString;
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
        if (items.isEmpty()) {
            return;
        }

        final int elementPadding = HudRendererLib.getPadding(config.coreSettings);
        int maxLineWidth = 0;
        for (ItemInfo item : items) {
            maxLineWidth = Math.max(maxLineWidth, item.textWidth());
        }

        final int itemTextOffset = ITEM_ICON_SIZE + elementPadding * 2;
        final int elementWidth = itemTextOffset + maxLineWidth;
        final int elementHeight =
                ITEM_ICON_SIZE * items.size() + elementPadding * (items.size() - 1);
        final CustomHudLayout.Origin origin =
                CustomHudLayout.place(
                        drawContext, config.coreSettings, elementWidth, elementHeight);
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
                        barX + DURABILITY_BAR_MAX_WIDTH,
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

    private static void addItem(
            final List<ItemInfo> items,
            final ItemStack stack,
            final ArmourInfoHudConfig config,
            final Font renderer) {
        if (stack.isEmpty()) {
            return;
        }

        final String text = generateItemInfo(stack, config);
        items.add(new ItemInfo(stack, text, renderer.width(text)));
    }

    private record ItemInfo(ItemStack stack, String text, int textWidth) {}

    @Override
    public ArmourInfoHudConfig getElementConfig() {
        return getConfig().armourInfoHudConfig;
    }
}
