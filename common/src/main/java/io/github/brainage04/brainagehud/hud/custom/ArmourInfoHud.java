package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.ArmourInfoHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.EnumDurabilityFormat;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.overrides.custom.LineSettings;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The durability of what the player wears and holds: a row of icons with the numbers above them, or
 * a list where that row does not fit or the names are shown. The names need room beside the hotbar.
 */
public class ArmourInfoHud implements ICoreHudElement<ArmourInfoHudConfig> {
    private static final int MAX_DISPLAYED_ITEMS = 6;
    private static final int ITEM_ICON_SIZE = 16;
    private static final int ICON_TEXT_GAP = 2;
    private static final int NUMBER_GAP = 2;
    private static final int TEXT_OFFSET_Y = 5;
    private static final int DURABILITY_BAR_OFFSET_Y = 13;

    // Hud.java:556-631 (26.3): the hotbar, and what the game draws on its right
    private static final int HALF_HOTBAR_WIDTH = 91;
    private static final int HOTBAR_SLOT_WIDTH = 20;
    private static final int SLOT_BORDER = 1;

    private final OncePerTick<List<ItemStack>> stacks = new OncePerTick<>(this::shownStacks);
    private final OncePerTick<TextList> namedTexts = new OncePerTick<>(() -> this.texts(true));
    private final OncePerTick<TextList> plainTexts = new OncePerTick<>(() -> this.texts(false));
    private final OncePerTick<TextList> numbers = new OncePerTick<>(this::shownNumbers);
    private final OncePerTick<Integer> slotWidth = new OncePerTick<>(this::widestSlot);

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
        if (Minecraft.getInstance().player == null) {
            return;
        }

        final Font renderer = Minecraft.getInstance().font;
        final ArmourInfoHudConfig config = this.getElementConfig();
        final CoreSettings settings = config.coreSettings;
        final List<ItemStack> stacks = this.stacks.get();
        if (stacks.isEmpty()) {
            HudRenderer.renderElement(renderer, drawContext, new TextList(), settings);
            return;
        }

        final int gap = HudRendererLib.getPadding(settings) * 2;
        final boolean isBesideHotbar = isBesideHotbar(settings);
        final int free =
                HudRenderer.getScaledWidth()
                        - (isBesideHotbar ? screenMargin() + afterHotbar() : gap * 2);
        final int slotWidth = config.showItemNames ? 0 : this.slotWidth.get();
        final int rowWidth = slotWidth * stacks.size() - (HOTBAR_SLOT_WIDTH - ITEM_ICON_SIZE);
        if (config.showItemNames || rowWidth > free) {
            this.drawList(
                    drawContext, stacks, config, renderer, gap, free - gap * 2 - screenMargin());
            return;
        }
        final float scale = numberScale(config);
        final int iconY =
                config.durabilityFormat == EnumDurabilityFormat.NONE
                        ? 0
                        : Mth.ceil(renderer.lineHeight * scale) + ICON_TEXT_GAP;
        final CustomHudLayout.Origin origin =
                place(drawContext, settings, rowWidth, iconY + ITEM_ICON_SIZE, 0);
        // the icons of the hotbar are one pixel closer to the bottom of the screen than a text box
        final int originY = origin.y() + (isBesideHotbar ? 1 : 0);
        final TextList shownNumbers = this.numbers.get();
        for (int i = 0; i < stacks.size(); i++) {
            final int iconX = origin.x() + i * slotWidth;
            drawItem(drawContext, stacks.get(i), iconX, originY + iconY, config);
            final Component text = shownNumbers.get(i);
            // the last pixel of a character is the space behind it
            final float textX = iconX + (ITEM_ICON_SIZE - (renderer.width(text) - 1) * scale) / 2;
            final float textY = originY + iconY - ICON_TEXT_GAP - renderer.lineHeight * scale;
            drawContext.pose().pushMatrix();
            drawContext.pose().translate(onScreenPixel(textX), onScreenPixel(textY));
            drawContext.pose().scale(scale, scale);
            drawText(drawContext, text, 0, 0, settings);
            drawContext.pose().popMatrix();
        }
    }

    private TextList shownNumbers() {
        final ArmourInfoHudConfig config = this.getElementConfig();
        final TextList texts = new TextList();
        for (ItemStack stack : this.stacks.get()) {
            texts.add(String.join("", shownDurability(stack, config)));
        }
        return texts;
    }

    /** The durability with leading zeros up to its longest number, if the player wants them. */
    private static List<String> shownDurability(
            final ItemStack stack, final ArmourInfoHudConfig config) {
        final List<String> texts = durability(stack, config);
        if (HudRendererLib.getNumberSpacing(config.coreSettings) != EnumNumberSpacing.FILL) {
            return texts;
        }
        final List<String> longest = durability(stack.getMaxDamage(), stack.getMaxDamage(), config);
        final List<String> filled = new ArrayList<>(texts);
        for (int i = 0; i < texts.size(); i += 2) {
            filled.set(i, NumberLines.fill(texts.get(i), longest.get(i).length()));
        }
        return filled;
    }

    private static float numberScale(final ArmourInfoHudConfig config) {
        return config.coreSettings
                        .elementOverrides
                        .lines()
                        .size(ConfigDefaults.ARMOUR_INFO_HUD_NUMBERS_LINE)
                / (float) LineSettings.FULL_SIZE;
    }

    private static float onScreenPixel(final float position) {
        final int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        return Math.round(position * guiScale) / (float) guiScale;
    }

    private void drawList(
            final GuiGraphicsExtractor drawContext,
            final List<ItemStack> stacks,
            final ArmourInfoHudConfig config,
            final Font renderer,
            final int iconGap,
            final int free) {
        TextList texts = (config.showItemNames ? this.namedTexts : this.plainTexts).get();
        int textWidth = widestText(texts, renderer);
        final int padding = HudRendererLib.getPadding(config.coreSettings);
        final int textOffset = ITEM_ICON_SIZE + iconGap;
        if (config.showItemNames && textOffset + textWidth > free) {
            texts = this.plainTexts.get();
            textWidth = widestText(texts, renderer);
        }
        final CustomHudLayout.Origin origin =
                place(
                        drawContext,
                        config.coreSettings,
                        textOffset + textWidth,
                        (ITEM_ICON_SIZE + padding) * stacks.size() - padding,
                        screenMargin() + iconGap);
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
            final int height,
            final int gap) {
        final int shift =
                isBesideHotbar(settings)
                        ? afterHotbar()
                                + gap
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
     * Where the item of the first armour slot is if the hotbar went on after an empty slot. The
     * attack indicator reaches 4 past that slot and the off-hand slot 9, so either takes a second.
     */
    private static int afterHotbar() {
        final Minecraft minecraft = Minecraft.getInstance();
        final Options options = minecraft.options;
        final boolean isSlotTaken =
                options.mainHand().get() == HumanoidArm.LEFT
                        ? minecraft.player != null && !minecraft.player.getOffhandItem().isEmpty()
                        : options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
        return HudRenderer.getScaledWidth() / 2
                + HALF_HOTBAR_WIDTH
                + SLOT_BORDER
                + HOTBAR_SLOT_WIDTH * (isSlotTaken ? 2 : 1);
    }

    private static int screenMargin() {
        return io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig().screenMargin;
    }

    private List<ItemStack> shownStacks() {
        final LocalPlayer player = Minecraft.getInstance().player;
        final ArmourInfoHudConfig config = this.getElementConfig();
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

    /** The hotbar's slot width, or more when the longest number without damage needs it. */
    private int widestSlot() {
        final ArmourInfoHudConfig config = this.getElementConfig();
        final Font renderer = Minecraft.getInstance().font;
        int width = HOTBAR_SLOT_WIDTH;
        for (ItemStack stack : this.stacks.get()) {
            final String widest =
                    String.join("", durability(stack.getMaxDamage(), stack.getMaxDamage(), config));
            width =
                    Math.max(
                            width,
                            Mth.ceil((renderer.width(widest) - 1) * numberScale(config))
                                    + NUMBER_GAP);
        }
        return width;
    }

    private TextList texts(final boolean showNames) {
        final ArmourInfoHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);
        for (ItemStack stack : this.stacks.get()) {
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
