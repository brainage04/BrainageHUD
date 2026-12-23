package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.ArmourInfoHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.EnumDurabilityFormat;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonColors;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The durability of what the player wears and holds: a row of icons with the numbers under them, or
 * a list where that row does not fit or the names are shown. The names need room beside the hotbar.
 */
public class ArmourInfoHud implements ICoreHudElement<ArmourInfoHudConfig> {
    private static final int MAX_DISPLAYED_ITEMS = 6;
    private static final int ITEM_ICON_SIZE = 16;
    private static final int TEXT_OFFSET_Y = 5;
    private static final int DURABILITY_BAR_OFFSET_Y = 13;

    // Hud.java:556-631 (26.3): the hotbar, and what the game draws on its right
    private static final int HALF_HOTBAR_WIDTH = 91;
    private static final int OFFHAND_SLOT_WIDTH = 29;
    private static final int ATTACK_INDICATOR_WIDTH = 24;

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
        return durability(
                itemStack.getMaxDamage() - itemStack.getDamageValue(),
                itemStack.getMaxDamage(),
                settings);
    }

    private static List<String> durability(
            final int currentDurability,
            final int maxDurability,
            final ArmourInfoHudConfig settings) {
        if (maxDurability <= 0) {
            return List.of();
        }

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
        final CoreSettings settings = config.coreSettings;
        final List<ItemStack> stacks = stacks(player, config);
        if (stacks.isEmpty()) {
            HudRenderer.renderElement(renderer, drawContext, new TextList(), settings);
            return;
        }

        final int gap = HudRendererLib.getPadding(settings) * 2;
        final int cellWidth = cellWidth(stacks, config, renderer);
        final int rowWidth = (cellWidth + gap) * stacks.size() - gap;
        final int free =
                isBesideHotbar(settings)
                        ? HudRenderer.getScaledWidth() - screenMargin() - besideHotbar()
                        : HudRenderer.getScaledWidth();
        if (!config.showItemNames && rowWidth + gap * 2 <= free) {
            final boolean hasNumbers = config.durabilityFormat != EnumDurabilityFormat.NONE;
            final int height = ITEM_ICON_SIZE + (hasNumbers ? renderer.lineHeight - 1 : 0);
            final CustomHudLayout.Origin origin = place(drawContext, settings, rowWidth, height);
            for (int i = 0; i < stacks.size(); i++) {
                final ItemStack stack = stacks.get(i);
                final int cellX = origin.x() + i * (cellWidth + gap);
                drawItem(
                        drawContext,
                        stack,
                        cellX + (cellWidth - ITEM_ICON_SIZE) / 2,
                        origin.y(),
                        config);
                final String text = String.join("", durability(stack, config));
                // the last pixel of a character is the space behind it
                final int textX = cellX + (cellWidth - renderer.width(text) + 1) / 2;
                drawText(
                        drawContext,
                        Component.literal(text),
                        textX,
                        origin.y() + ITEM_ICON_SIZE,
                        settings);
            }
        } else {
            drawList(drawContext, stacks, config, renderer, gap, free - gap * 2);
        }
    }

    private static void drawList(
            final GuiGraphicsExtractor drawContext,
            final List<ItemStack> stacks,
            final ArmourInfoHudConfig config,
            final Font renderer,
            final int iconGap,
            final int free) {
        TextList texts = texts(stacks, config, config.showItemNames);
        int textWidth = widestText(texts, renderer);
        final int padding = HudRendererLib.getPadding(config.coreSettings);
        final int textOffset = ITEM_ICON_SIZE + iconGap;
        if (config.showItemNames && textOffset + textWidth > free) {
            texts = texts(stacks, config, false);
            textWidth = widestText(texts, renderer);
        }
        final CustomHudLayout.Origin origin =
                place(
                        drawContext,
                        config.coreSettings,
                        textOffset + textWidth,
                        (ITEM_ICON_SIZE + padding) * stacks.size() - padding);
        for (int i = 0; i < stacks.size(); i++) {
            final int itemY = origin.y() + i * (ITEM_ICON_SIZE + padding);
            drawItem(drawContext, stacks.get(i), origin.x(), itemY, config);
            drawText(
                    drawContext,
                    texts.get(i),
                    HudRenderer.alignContentX(
                            config.coreSettings,
                            origin.x() + textOffset,
                            textWidth,
                            renderer.width(texts.get(i))),
                    itemY + TEXT_OFFSET_Y,
                    config.coreSettings);
        }
    }

    private static int widestText(final TextList texts, final Font renderer) {
        int width = 0;
        for (Component text : texts) {
            width = Math.max(width, renderer.width(text));
        }
        return width;
    }

    private static CustomHudLayout.Origin place(
            final GuiGraphicsExtractor drawContext,
            final CoreSettings settings,
            final int width,
            final int height) {
        final int shift =
                isBesideHotbar(settings)
                        ? besideHotbar()
                                + HudRendererLib.getPadding(settings) * 2
                                - HudRenderer.getPosX(settings, width)
                                + settings.shiftX
                        : 0;
        settings.x += shift;
        try {
            return CustomHudLayout.place(drawContext, settings, width, height);
        } finally {
            settings.x -= shift;
        }
    }

    private static void drawItem(
            final GuiGraphicsExtractor drawContext,
            final ItemStack stack,
            final int x,
            final int y,
            final ArmourInfoHudConfig config) {
        drawContext.item(stack, x, y);
        if (config.showDurabilityBar && stack.getMaxDamage() > 0 && stack.getDamageValue() > 0) {
            final int barX = x + 2;
            final int barY = y + DURABILITY_BAR_OFFSET_Y;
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
                    barX + stack.getBarWidth(),
                    barY + 1,
                    stack.getBarColor() | CommonColors.BLACK);
        }
    }

    private static void drawText(
            final GuiGraphicsExtractor drawContext,
            final Component text,
            final int x,
            final int y,
            final CoreSettings settings) {
        drawContext.text(
                Minecraft.getInstance().font,
                text,
                x,
                y,
                HudRendererLib.getTextColour(settings),
                HudRendererLib.getTextShadows(settings));
    }

    private static boolean isBesideHotbar(final CoreSettings settings) {
        return settings.x == ConfigDefaults.ARMOUR_INFO_HUD_DEFAULT_X
                && settings.y == ConfigDefaults.ARMOUR_INFO_HUD_DEFAULT_Y
                && settings.elementAnchor == EnumElementAnchor.BOTTOM;
    }

    /**
     * Where the element starts at its default place: right of the hotbar, and of the off-hand slot
     * or the attack indicator that the game draws there with these settings.
     */
    private static int besideHotbar() {
        final Options options = Minecraft.getInstance().options;
        int left = HudRenderer.getScaledWidth() / 2 + HALF_HOTBAR_WIDTH;
        if (options.mainHand().get() == HumanoidArm.LEFT) {
            left += OFFHAND_SLOT_WIDTH;
        } else if (options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            left += ATTACK_INDICATOR_WIDTH;
        }
        return left + screenMargin();
    }

    private static int screenMargin() {
        return io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig().screenMargin;
    }

    /** What to add to the X setting to keep the element in place when it leaves the hotbar. */
    public static int takeFromHotbar() {
        final CoreSettings settings = getConfig().armourInfoHudConfig.coreSettings;
        final ElementCorners corners = HudSpace.corners(settings);
        if (!isBesideHotbar(settings) || corners == null || corners.right <= corners.left) {
            return 0;
        }
        final int padding = HudRendererLib.getPadding(settings) * 2;
        return corners.left
                + padding
                - HudRenderer.getPosX(settings, corners.right - corners.left - padding * 2);
    }

    private static List<ItemStack> stacks(
            final LocalPlayer player, final ArmourInfoHudConfig config) {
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
        return stacks;
    }

    /** The width of an icon or of the longest number without damage, so that wear moves nothing. */
    private static int cellWidth(
            final List<ItemStack> stacks, final ArmourInfoHudConfig config, final Font renderer) {
        int width = ITEM_ICON_SIZE;
        for (ItemStack stack : stacks) {
            final String widest =
                    String.join("", durability(stack.getMaxDamage(), stack.getMaxDamage(), config));
            width = Math.max(width, renderer.width(widest) - 1);
        }
        return width;
    }

    private static TextList texts(
            final List<ItemStack> stacks,
            final ArmourInfoHudConfig config,
            final boolean showNames) {
        final NumberLines lines = new NumberLines(config.coreSettings);
        for (ItemStack stack : stacks) {
            final NumberLines.Line line = lines.line("items");
            final String name = showNames ? itemName(stack, config) : "";
            final List<String> durability = durability(stack, config);
            if (durability.isEmpty()) {
                line.text(name);
            } else {
                // without a name the icon takes its place
                line.label(name);
            }
            final List<String> undamaged =
                    durability(stack.getMaxDamage(), stack.getMaxDamage(), config);
            for (int i = 0; i < durability.size(); i += 2) {
                line.value(durability.get(i), undamaged.get(i)).text(durability.get(i + 1));
            }
        }
        return lines.build();
    }

    @Override
    public boolean listsNamesAndValues() {
        return true;
    }

    @Override
    public ArmourInfoHudConfig getElementConfig() {
        return getConfig().armourInfoHudConfig;
    }
}
