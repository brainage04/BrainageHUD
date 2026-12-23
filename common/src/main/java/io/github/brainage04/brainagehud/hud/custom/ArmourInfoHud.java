package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.custom.armour_info.ArmourInfoHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.EnumDurabilityFormat;
import io.github.brainage04.brainagehud.hud.IYieldingHudElement;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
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
        return itemName(itemStack, settings) + String.join("", durability(itemStack, settings));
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

    /** The numbers of the durability, each followed by the text after it. */
    private static List<String> durability(
            final ItemStack itemStack, final ArmourInfoHudConfig settings) {
        final int maxDurability = itemStack.getMaxDamage();
        if (maxDurability <= 0) {
            return List.of();
        }

        final int currentDurability = maxDurability - itemStack.getDamageValue();
        final String current = Integer.toString(currentDurability);
        return switch (settings.durabilityFormat) {
            case NONE -> List.of();
            case FIRST_NUMBER -> List.of(current, "");
            case BOTH_NUMBERS -> List.of(current, " / ", Integer.toString(maxDurability), "");
            case PERCENTAGE ->
                    List.of(
                            MathUtils.roundDecimalPlaces(
                                    (double) currentDurability
                                            / maxDurability
                                            * MathUtils.PERCENT_SCALE,
                                    settings.durabilityDecimalPlaces),
                            "%");
        };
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
            final int itemPosY = posY + i * (ITEM_ICON_SIZE + elementPadding);
            final int linePosY = itemPosY + TEXT_OFFSET_Y;

            drawContext.item(item.stack(), posX, itemPosY);

            if (config.showDurabilityBar
                    && item.stack().getMaxDamage() > 0
                    && item.stack().getDamageValue() > 0) {
                final int barWidth = item.stack().getBarWidth();
                final int barColour = item.stack().getBarColor();
                final int barX = posX + 2;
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
                    HudRenderer.alignContentX(
                            config.coreSettings,
                            posX + itemTextOffset,
                            elementWidth - itemTextOffset,
                            item.textWidth()),
                    linePosY,
                    HudRendererLib.getTextColour(config.coreSettings),
                    HudRendererLib.getTextShadows(config.coreSettings));
        }
    }

    private static List<ItemInfo> items(
            final LocalPlayer player, final ArmourInfoHudConfig config, final Font renderer) {
        final List<ItemStack> stacks = new ArrayList<>(MAX_DISPLAYED_ITEMS);

        if (config.showOffHand) {
            stacks.add(player.getOffhandItem());
        }
        if (config.showMainHand) {
            stacks.add(player.getMainHandItem());
        }
        if (config.showArmour) {
            stacks.add(player.getItemBySlot(EquipmentSlot.HEAD));
            stacks.add(player.getItemBySlot(EquipmentSlot.CHEST));
            stacks.add(player.getItemBySlot(EquipmentSlot.LEGS));
            stacks.add(player.getItemBySlot(EquipmentSlot.FEET));
        }
        stacks.removeIf(ItemStack::isEmpty);

        final NumberLines lines = new NumberLines(config.coreSettings);
        for (ItemStack stack : stacks) {
            final NumberLines.Line line = lines.line("items");
            final List<String> durability = durability(stack, config);
            if (durability.isEmpty()) {
                line.text(itemName(stack, config));
            } else {
                // without a name the icon takes its place
                line.label(itemName(stack, config));
            }
            for (int i = 0; i < durability.size(); i += 2) {
                line.value(durability.get(i)).text(durability.get(i + 1));
            }
        }
        final TextList texts = lines.build();
        final List<ItemInfo> items = new ArrayList<>(stacks.size());
        for (int i = 0; i < stacks.size(); i++) {
            items.add(new ItemInfo(stacks.get(i), texts.get(i), renderer.width(texts.get(i))));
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

    private record ItemInfo(ItemStack stack, Component text, int textWidth) {}

    @Override
    public ArmourInfoHudConfig getElementConfig() {
        return getConfig().armourInfoHudConfig;
    }
}
