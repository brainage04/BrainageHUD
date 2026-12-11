package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.item_log.ItemLogHudConfig;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.event.ModTickEvents;
import io.github.brainage04.brainagehud.util.ItemChangeLog;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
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
 * configured time and scale together as one panel.
 */
public class ItemLogHud implements ICoreHudElement<ItemLogHudConfig> {
    static final int ICON_SIZE = 16;
    static final int ICON_TEXT_GAP = 4;
    private static final int PERCENT = 100;
    private static final int GAIN_COLOUR = 0x55FF55;
    private static final int LOSS_COLOUR = 0xFF5555;
    private static final int ALPHA_SHIFT = 24;
    private static final int MAX_ALPHA = 0xFF;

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

    @Override
    public void render(
            final GuiGraphicsExtractor drawContext, final DeltaTracker renderTickCounter) {
        final Minecraft minecraft = Minecraft.getInstance();
        final ItemLogHudConfig config = this.getElementConfig();
        final ItemChangeLog<Item> log = ModItemLogEvents.log();
        final int rowCount = Math.min(log.size(), config.maxEntries);
        final boolean preview = rowCount == 0 && minecraft.gui.screen() instanceof HudElementEditor;

        if (rowCount == 0 && !preview) {
            HudRenderer.renderElement(minecraft.font, drawContext, NO_LINES, config.coreSettings);
            return;
        }

        final Font font = minecraft.font;
        final CoreSettings coreSettings = config.coreSettings;
        final int shownRows = preview ? 2 : rowCount;
        final int elementPadding = HudRendererLib.getPadding(coreSettings);
        final float scale = config.scalePercent / (float) PERCENT;

        int contentWidth = 0;
        for (int i = 0; i < shownRows; i++) {
            contentWidth = Math.max(contentWidth, this.view(font, row(log, preview, i), i).width());
        }
        final int contentHeight = ICON_SIZE * shownRows + elementPadding * (shownRows - 1);
        final int scaledWidth = (int) Math.ceil(contentWidth * scale);
        final int scaledHeight = (int) Math.ceil(contentHeight * scale);

        final CustomHudLayout.Origin origin =
                CustomHudLayout.place(drawContext, coreSettings, scaledWidth, scaledHeight);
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
            final String deltaText = formatDelta(row.delta());
            final Component delta = Component.literal(deltaText);
            final Component name = stack.getHoverName();
            final int nameOffset = ICON_SIZE + ICON_TEXT_GAP + font.width(deltaText + " ");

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
