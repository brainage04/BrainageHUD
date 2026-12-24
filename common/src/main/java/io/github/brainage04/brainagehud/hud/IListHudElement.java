package io.github.brainage04.brainagehud.hud;

import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A list that gets shorter when its stack has too little room, and says by how much. */
interface IListHudElement<T extends ICoreSettingsContainer> extends IBasicCoreHudElement<T> {
    /** A title, one entry and the count of the others. */
    int LEAST_LINES = 3;

    /** Every line of the list. */
    NumberLines allLines();

    @Override
    default boolean listsNamesAndValues() {
        return true;
    }

    @Override
    default TextList getLines() {
        return this.allLines().build();
    }

    @Override
    default int leastHeight(final int fullHeight) {
        final CoreSettings settings = this.getElementConfig().getCoreSettings();
        return canGetShorter(settings)
                ? Math.min(fullHeight, HudSpace.boxHeight(settings, LEAST_LINES))
                : fullHeight;
    }

    @Override
    default int heightWithin(final int fullHeight, final int maxHeight) {
        final CoreSettings settings = this.getElementConfig().getCoreSettings();
        return canGetShorter(settings)
                ? HudSpace.boxHeight(settings, HudSpace.linesWithin(settings, maxHeight))
                : fullHeight;
    }

    /** Lines that wrap at a maximum width have no fixed height, so all of them stay. */
    private static boolean canGetShorter(final CoreSettings settings) {
        return HudRendererLib.getMaxWidth(settings) <= 0;
    }

    @Override
    default void extractRenderState(
            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
        final CoreSettings settings = this.getElementConfig().getCoreSettings();
        if (!settings.enabled || !canGetShorter(settings)) {
            HudRenderer.render(graphics, deltaTracker, this);
            return;
        }
        final NumberLines lines = this.allLines();
        if (lines.size() == 0) {
            HudRenderer.hide(settings);
            return;
        }
        final Font font = Minecraft.getInstance().font;
        final int padding = HudRendererLib.getPadding(settings) * 4;
        final ElementCorners box =
                HudRenderer.place(
                        settings,
                        lines.width() + padding,
                        HudSpace.boxHeight(settings, lines.size()));
        if (settings.hasNoRoom) {
            return;
        }
        HudSpace.shorten(lines, HudSpace.linesWithin(settings, box.bottom - box.top));
        HudRenderer.drawLines(
                font, graphics, lines.build(box.right - box.left - padding), box, settings);
    }
}
