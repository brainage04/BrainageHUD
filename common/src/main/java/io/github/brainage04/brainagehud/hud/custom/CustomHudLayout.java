package io.github.brainage04.brainagehud.hud.custom;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.Nullable;

final class CustomHudLayout {
    /** The part of the box inside its padding. In a stack it can be wider than the content. */
    record Content(int x, int y, int width, int height) {}

    private CustomHudLayout() {}

    /** Draws the backdrop, and returns null when there is no place for the element. */
    static @Nullable Content place(
            final GuiGraphicsExtractor drawContext,
            final CoreSettings coreSettings,
            final int contentWidth,
            final int contentHeight) {
        final int padding = HudRendererLib.getPadding(coreSettings) * 2;
        final ElementCorners box =
                HudRenderer.place(
                        coreSettings, contentWidth + padding * 2, contentHeight + padding * 2);
        if (coreSettings.hasNoRoom) {
            return null;
        }
        HudRenderer.renderBackdrop(drawContext, box, coreSettings);
        return new Content(
                box.left + padding,
                box.top + padding,
                box.right - box.left - padding * 2,
                box.bottom - box.top - padding * 2);
    }
}
