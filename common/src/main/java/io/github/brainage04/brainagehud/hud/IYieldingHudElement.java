package io.github.brainage04.brainagehud.hud;

import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * An element that starts below any element in its way when it is anchored to the top, and is left
 * out when no place has room for it. {@link HudSpace#collectNeighbours} says who yields to whom.
 */
public interface IYieldingHudElement<T extends ICoreSettingsContainer> extends ICoreHudElement<T> {
    TextList NO_LINES = new TextList();

    /** The width of the content and the least height it can be drawn at. */
    record Size(int width, int leastHeight) {}

    Size size();

    @Override
    default void extractRenderState(
            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
        final CoreSettings settings = this.getElementConfig().getCoreSettings();
        if (!settings.enabled) {
            return;
        }
        final Size size = this.size();
        final int shift = HudSpace.shiftDown(settings, size.width(), size.leastHeight());
        if (shift == HudSpace.NO_ROOM) {
            HudRenderer.renderElement(Minecraft.getInstance().font, graphics, NO_LINES, settings);
            return;
        }
        settings.y += shift;
        try {
            HudRenderer.render(graphics, deltaTracker, this);
        } finally {
            settings.y -= shift;
        }
    }
}
