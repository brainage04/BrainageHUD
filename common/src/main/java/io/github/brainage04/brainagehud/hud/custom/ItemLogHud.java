package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.item_log.ItemLogHudConfig;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.event.ModTickEvents;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.ItemChangeLog;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
    private static final int GAIN_COLOUR = 0x55FF55;
    private static final int LOSS_COLOUR = 0xFF5555;
    private static final int ALPHA_SHIFT = 24;
    private static final int MAX_ALPHA = 0xFF;

    /** Fifteen full stacks of one item within the few seconds that a row stays. */
    private static final String WIDEST_DELTA = "+999";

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

    static String formatDelta(final int delta) {
        return "%+dx".formatted(delta);
    }

    private final RowView[] views = new RowView[ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES];
    private final List<ElementCorners> neighbours = new ArrayList<>();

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

        int contentWidth = 0;
        for (int i = 0; i < shownRows; i++) {
            contentWidth = Math.max(contentWidth, this.view(font, row(log, preview, i), i).width());
        }
        final int scaledWidth = (int) Math.ceil(contentWidth * scale);
        int shiftDown = 0;
        if (isAnchoredToTop(coreSettings.elementAnchor)) {
            HudSpace.collectNeighbours(coreSettings, this.neighbours);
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

            final RowView view = this.view(font, row, i);
            final int rowX = HudRenderer.alignContentX(coreSettings, 0, contentWidth, view.width());
            final int rowY = i * (ICON_SIZE + elementPadding);
            final int textY = rowY + (ICON_SIZE - font.lineHeight) / 2;
            final int deltaColour = row.delta() > 0 ? GAIN_COLOUR : LOSS_COLOUR;

            drawContext.item(view.stack(), rowX, rowY);
            drawContext.text(
                    font,
                    view.delta(),
                    rowX + ICON_SIZE + ICON_TEXT_GAP,
                    textY,
                    alpha << ALPHA_SHIFT | deltaColour,
                    textShadows);
            drawContext.text(
                    font,
                    view.name(),
                    rowX + view.nameOffset(),
                    textY,
                    alpha << ALPHA_SHIFT | (textColour & ~(MAX_ALPHA << ALPHA_SHIFT)),
                    textShadows);
        }
        drawContext.pose().popMatrix();
    }

    private void renderNothing(final GuiGraphicsExtractor drawContext) {
        HudRenderer.renderElement(
                Minecraft.getInstance().font,
                drawContext,
                NO_LINES,
                this.getElementConfig().coreSettings);
    }

    private static int scaledHeight(final int rows, final int elementPadding, final float scale) {
        return (int) Math.ceil((ICON_SIZE * rows + elementPadding * (rows - 1)) * scale);
    }

    private static boolean isAnchoredToTop(final EnumElementAnchor anchor) {
        return switch (anchor) {
            case TOP_LEFT, TOP, TOP_RIGHT -> true;
            default -> false;
        };
    }

    private static ItemChangeLog.Row<Item> row(
            final ItemChangeLog<Item> log, final boolean preview, final int index) {
        if (preview) {
            return index == 0 ? PREVIEW_GAIN : PREVIEW_LOSS;
        }
        return log.row(index);
    }

    private RowView view(final Font font, final ItemChangeLog.Row<Item> row, final int index) {
        RowView view = this.views[index];

        if (view == null || view.row() != row || view.font() != font) {
            final ItemStack stack = row.item().getDefaultInstance();
            final Component delta = FixedNumbers.line(formatDelta(row.delta()), WIDEST_DELTA);
            final Component name = stack.getHoverName();
            final int nameOffset = ICON_SIZE + ICON_TEXT_GAP + font.width(delta) + font.width(" ");

            view =
                    new RowView(
                            row,
                            font,
                            stack,
                            delta,
                            name,
                            nameOffset,
                            nameOffset + font.width(name));
            this.views[index] = view;
        }

        return view;
    }

    private record RowView(
            ItemChangeLog.Row<Item> row,
            Font font,
            ItemStack stack,
            Component delta,
            Component name,
            int nameOffset,
            int width) {}

    @Override
    public ItemLogHudConfig getElementConfig() {
        return getConfig().itemLogHudConfig;
    }
}
