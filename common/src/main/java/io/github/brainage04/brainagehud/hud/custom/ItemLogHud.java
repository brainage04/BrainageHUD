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
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Lists the items the player just gained or lost, newest first, as {@code [icon] +3x Item Name} or
 * {@code [icon] -3x Item Name}. The rows come from {@link ModItemLogEvents}, fade out over the
 * configured time and scale together as one panel. Anchored to the top, the panel starts below any
 * element that is in its way and lists as many rows as fit above the next one.
 */
public class ItemLogHud implements ICoreHudElement<ItemLogHudConfig> {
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
    private static final TextList NO_LINES = new TextList();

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

    private final List<ElementCorners> neighbours = new ArrayList<>();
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
            this.renderNothing(drawContext);
            return;
        }

        final Font font = minecraft.font;
        final CoreSettings coreSettings = config.coreSettings;
        int shownRows = preview ? 2 : rowCount;
        final int elementPadding = HudRendererLib.getPadding(coreSettings);
        final float scale = config.scalePercent / (float) PERCENT;

        TextList texts = texts(coreSettings, log, preview, shownRows);
        int widest = this.measure(texts, font);
        int scaledWidth = scaledWidth(widest, scale);
        int shiftDown = 0;
        if (HudSpace.isAnchoredToTop(coreSettings.elementAnchor)) {
            HudSpace.collectObstacles(coreSettings, this.neighbours);
            VanillaHud.collectDrawn(this.neighbours);
            final int backdropPadding = elementPadding * 2;
            final int left = HudRenderer.getPosX(coreSettings, scaledWidth) - backdropPadding;
            final int right = left + scaledWidth + backdropPadding * 2;
            final int contentTop = HudRenderer.getPosY(coreSettings, 0);
            final int top = contentTop - backdropPadding;
            final int freeTop =
                    HudSpace.firstFreeTop(
                            left,
                            right,
                            top,
                            backdropPadding + scaledHeight(1, elementPadding, scale),
                            this.neighbours);
            shiftDown = freeTop - top;
            final int room =
                    HudSpace.freeBottom(
                                    left,
                                    right,
                                    freeTop,
                                    HudRenderer.getScaledHeight(),
                                    this.neighbours)
                            - contentTop
                            - shiftDown;
            while (shownRows > 0 && scaledHeight(shownRows, elementPadding, scale) > room) {
                shownRows--;
            }
            if (shownRows == 0) {
                this.renderNothing(drawContext);
                return;
            }
            if (shownRows < texts.size()) {
                texts = texts(coreSettings, log, preview, shownRows);
                widest = this.measure(texts, font);
                scaledWidth = scaledWidth(widest, scale);
            }
        }

        final CustomHudLayout.Origin origin =
                CustomHudLayout.place(
                        drawContext,
                        coreSettings,
                        scaledWidth,
                        scaledHeight(shownRows, elementPadding, scale),
                        shiftDown);
        final float tick =
                ModTickEvents.getTicks() + renderTickCounter.getGameTimeDeltaPartialTick(false);
        final int textColour = HudRendererLib.getTextColour(coreSettings);
        final boolean textShadows = HudRendererLib.getTextShadows(coreSettings);

        drawContext.pose().pushMatrix();
        drawContext.pose().translate(origin.x(), origin.y());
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
                    HudRenderer.alignContentX(coreSettings, TEXT_OFFSET, widest, this.textWidths[i]);

            FadedItems.draw(
                    drawContext,
                    row.item().getDefaultInstance(),
                    textX + leadingSpace(font, text) - TEXT_OFFSET,
                    rowY,
                    alpha);
            drawContext.text(
                    font,
                    text,
                    textX,
                    rowY + (ICON_SIZE - font.lineHeight) / 2,
                    ARGB.color(alpha, textColour),
                    textShadows);
        }
        drawContext.pose().popMatrix();
    }

    /** The width of the spacing that NumberLines puts before the text of a shorter row. */
    private static int leadingSpace(final Font font, final Component text) {
        final int[] width = {0};
        text.getVisualOrderText()
                .accept(
                        (_, style, character) -> {
                            if (character < NARROWEST_SPACE
                                    || character > WIDEST_SPACE) {
                                return false;
                            }
                            width[0] +=
                                    font.width(FormattedCharSequence.codepoint(character, style));
                            return true;
                        });
        return width[0];
    }

    private void renderNothing(final GuiGraphicsExtractor drawContext) {
        HudRenderer.renderElement(
                Minecraft.getInstance().font,
                drawContext,
                NO_LINES,
                this.getElementConfig().coreSettings);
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
        return (int) Math.ceil((TEXT_OFFSET + widestText) * scale);
    }

    private static int scaledHeight(final int rows, final int elementPadding, final float scale) {
        return (int) Math.ceil((ICON_SIZE * rows + elementPadding * (rows - 1)) * scale);
    }

    private static ItemChangeLog.Row<Item> row(
            final ItemChangeLog<Item> log, final boolean preview, final int index) {
        if (preview) {
            return index == 0 ? PREVIEW_GAIN : PREVIEW_LOSS;
        }
        return log.row(index);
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
                    .text(row.item().getDefaultInstance().getHoverName());
        }
        return lines.build();
    }

    @Override
    public boolean placesItself() {
        return HudSpace.isAnchoredToTop(this.getElementConfig().coreSettings.elementAnchor);
    }

    @Override
    public ItemLogHudConfig getElementConfig() {
        return getConfig().itemLogHudConfig;
    }
}
