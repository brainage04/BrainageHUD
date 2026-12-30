package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.item_log.ItemLogHudConfig;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.event.ModTickEvents;
import io.github.brainage04.brainagehud.util.FadedItems;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.ItemChangeLog;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Lists the items the player just gained or lost, newest first, as {@code [icon] +3x Item Name} or
 * {@code [icon] -3x Item Name}. The rows come from {@link ModItemLogEvents}, fade out over the
 * configured time and scale together as one panel, which lists as many rows as it has room for.
 */
public class ItemLogHud implements ICoreHudElement<ItemLogHudConfig> {
    /** It comes and goes, so it makes no other element go. */
    private static final int LEAVE_OUT_ORDER = 4;

    static final int ICON_SIZE = 16;
    static final int ICON_TEXT_GAP = 4;
    private static final int PERCENT = 100;
    private static final int TEXT_OFFSET = ICON_SIZE + ICON_TEXT_GAP;
    private static final Style GAIN_STYLE = Style.EMPTY.applyFormat(ChatFormatting.GREEN);
    private static final Style LOSS_STYLE = Style.EMPTY.applyFormat(ChatFormatting.RED);
    private static final int MAX_ALPHA = 0xFF;

    // assets/hudrendererlib/font/spacing.json: the characters of NumberLines' spacing
    private static final char NARROWEST_SPACE = '\u2000';
    private static final char WIDEST_SPACE = '\u2008';

    /** How long the end of a row's life takes to fade out. */
    static final int FADE_OUT_TICKS = SharedConstants.TICKS_PER_SECOND / 2;

    private static final int PREVIEW_COBBLESTONE_COUNT = 16;
    private static final int PREVIEW_APPLE_COUNT = -1;
    private static final long PREVIEW_EXPIRY = Long.MAX_VALUE;

    /** Shown while the element editor is open and nothing was gained or lost lately. */
    private static final ItemChangeLog.Row<Item> PREVIEW_GAIN =
            new ItemChangeLog.Row<>(Items.COBBLESTONE, PREVIEW_COBBLESTONE_COUNT, PREVIEW_EXPIRY);

    private static final ItemChangeLog.Row<Item> PREVIEW_LOSS =
            new ItemChangeLog.Row<>(Items.APPLE, PREVIEW_APPLE_COUNT, PREVIEW_EXPIRY);

    /** The alpha of a row with {@code remainingTicks} left, from {@code 0} to {@code 255}. */
    static int fadeAlpha(final float remainingTicks) {
        if (remainingTicks >= FADE_OUT_TICKS) {
            return MAX_ALPHA;
        }
        return Math.clamp(Math.round(MAX_ALPHA * remainingTicks / FADE_OUT_TICKS), 0, MAX_ALPHA);
    }

    private final int[] textWidths = new int[ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES];

    @Override
    public void render(
            final GuiGraphicsExtractor drawContext, final DeltaTracker renderTickCounter) {
        final Minecraft minecraft = Minecraft.getInstance();
        final ItemLogHudConfig config = this.getElementConfig();
        final ItemChangeLog<Item> log = ModItemLogEvents.log();
        final int rowCount = Math.min(log.size(), config.maxEntries);
        final boolean preview = rowCount == 0 && minecraft.gui.screen() instanceof HudElementEditor;

        if (rowCount == 0 && !preview) {
            HudRenderer.hide(config.coreSettings);
            return;
        }

        final Font font = minecraft.font;
        final CoreSettings coreSettings = config.coreSettings;
        final int rows = preview ? 2 : rowCount;
        final int elementPadding = HudRendererLib.getPadding(coreSettings);
        final float scale = config.scalePercent / (float) PERCENT;

        final TextList texts = texts(coreSettings, log, preview, rows);
        final int ownWidth = this.measure(texts, font);
        final CustomHudLayout.Content content =
                CustomHudLayout.place(
                        drawContext,
                        coreSettings,
                        scaledWidth(ownWidth, scale),
                        scaledHeight(rows, elementPadding, scale));
        if (content == null) {
            return;
        }
        final int shownRows = rowsWithin(content.height(), elementPadding, scale);
        final int widest =
                Math.max(
                        ownWidth,
                        (int) (content.width() / scale) - TEXT_OFFSET + HudRenderer.EMPTY_COLUMNS);
        final float tick =
                ModTickEvents.getTicks() + renderTickCounter.getGameTimeDeltaPartialTick(false);
        final int textColour = HudRendererLib.getTextColour(coreSettings);

        drawContext.pose().pushMatrix();
        drawContext.pose().translate(content.x(), content.y());
        drawContext.pose().scale(scale, scale);
        for (int i = 0; i < shownRows; i++) {
            final ItemChangeLog.Row<Item> row = row(log, preview, i);
            final int alpha = fadeAlpha(row.expiresAtTick() - tick);
            if (alpha <= 0) {
                continue;
            }

            final Component text = texts.get(i);
            final int rowY = i * (ICON_SIZE + elementPadding);

            final int textX =
                    HudRenderer.alignContentX(
                            coreSettings, TEXT_OFFSET, widest, this.textWidths[i]);

            FadedItems.draw(
                    drawContext,
                    icon(row),
                    textX + leadingSpace(font, text) - TEXT_OFFSET,
                    rowY,
                    alpha);
            HudRenderer.drawText(
                    drawContext,
                    font,
                    text.getVisualOrderText(),
                    textX,
                    rowY + (ICON_SIZE - font.lineHeight + HudRenderer.EMPTY_ROWS) / 2,
                    ARGB.color(alpha, textColour),
                    coreSettings);
        }
        drawContext.pose().popMatrix();
    }

    /** The width of the spacing that NumberLines puts before the text of a shorter row. */
    private static int leadingSpace(final Font font, final Component text) {
        final int[] width = {0};
        text.getVisualOrderText()
                .accept(
                        (_, style, character) -> {
                            if (character < NARROWEST_SPACE || character > WIDEST_SPACE) {
                                return false;
                            }
                            width[0] +=
                                    font.width(FormattedCharSequence.codepoint(character, style));
                            return true;
                        });
        return width[0];
    }

    private int measure(final TextList texts, final Font font) {
        int widest = 0;
        for (int i = 0; i < texts.size(); i++) {
            this.textWidths[i] = font.width(texts.get(i));
            widest = Math.max(widest, this.textWidths[i]);
        }
        return widest;
    }

    private static int scaledWidth(final int widestText, final float scale) {
        return (int) Math.ceil((TEXT_OFFSET + widestText - HudRenderer.EMPTY_COLUMNS) * scale);
    }

    private static int scaledHeight(final int rows, final int elementPadding, final float scale) {
        return (int) Math.ceil((ICON_SIZE * rows + elementPadding * (rows - 1)) * scale);
    }

    private static int rowsWithin(final int height, final int elementPadding, final float scale) {
        return (int) ((height / scale + elementPadding) / (ICON_SIZE + elementPadding));
    }

    private static ItemChangeLog.Row<Item> row(
            final ItemChangeLog<Item> log, final boolean preview, final int index) {
        if (preview) {
            return index == 0 ? PREVIEW_GAIN : PREVIEW_LOSS;
        }
        return log.row(index);
    }

    static ItemStack icon(final ItemChangeLog.Row<Item> row) {
        final ItemStack stack = row.item().getDefaultInstance();
        if (row.hasFoil() != stack.hasFoil()) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, row.hasFoil());
        }
        return stack;
    }

    static String formatDelta(final int delta) {
        return "%+d".formatted(delta);
    }

    private static TextList texts(
            final CoreSettings coreSettings,
            final ItemChangeLog<Item> log,
            final boolean preview,
            final int rowCount) {
        final NumberLines lines = new NumberLines(coreSettings);
        for (int i = 0; i < rowCount; i++) {
            final ItemChangeLog.Row<Item> row = row(log, preview, i);
            lines.line("rows")
                    .style(row.delta() > 0 ? GAIN_STYLE : LOSS_STYLE)
                    .value(formatDelta(row.delta()))
                    .text("x")
                    .style(Style.EMPTY)
                    .text(" ")
                    .text(name(coreSettings, row));
        }
        return lines.build(0);
    }

    private int boxHeight(final int rows) {
        final ItemLogHudConfig config = this.getElementConfig();
        final int padding = HudRendererLib.getPadding(config.coreSettings);
        return scaledHeight(rows, padding, config.scalePercent / (float) PERCENT)
                + HudRenderer.boxPadding(config.coreSettings) * 2;
    }

    /** Cut so that the log takes at most a quarter of the screen. */
    private static Component name(
            final CoreSettings coreSettings, final ItemChangeLog.Row<Item> row) {
        final Font font = Minecraft.getInstance().font;
        final int room =
                HudSpace.sideWidth(coreSettings)
                        - TEXT_OFFSET
                        - font.width(formatDelta(row.delta()) + "x ");
        return Component.literal(
                HudSpace.cut(row.item().getDefaultInstance().getHoverName().getString(), room));
    }

    @Override
    public int leastHeight(final int fullHeight) {
        return Math.min(fullHeight, this.boxHeight(1));
    }

    @Override
    public int heightWithin(final int fullHeight, final int maxHeight) {
        final ItemLogHudConfig config = this.getElementConfig();
        final int padding = HudRendererLib.getPadding(config.coreSettings);
        return this.boxHeight(
                rowsWithin(
                        maxHeight - HudRenderer.boxPadding(config.coreSettings) * 2,
                        padding,
                        config.scalePercent / (float) PERCENT));
    }

    @Override
    public boolean keepsOwnWidth() {
        return true;
    }

    @Override
    public int leaveOutOrder() {
        return LEAVE_OUT_ORDER;
    }

    @Override
    public ItemLogHudConfig getElementConfig() {
        return getConfig().itemLogHudConfig;
    }
}
