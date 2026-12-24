package io.github.brainage04.brainagehud.hud.custom;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class CustomHudLayout {
    record Origin(int x, int y) {}

    private CustomHudLayout() {}

    static Origin place(
            final GuiGraphicsExtractor drawContext,
            final CoreSettings coreSettings,
            final int contentWidth,
            final int contentHeight) {
        return place(drawContext, coreSettings, contentWidth, contentHeight, 0);
    }

    static Origin place(
            final GuiGraphicsExtractor drawContext,
            final CoreSettings coreSettings,
            final int contentWidth,
            final int contentHeight,
            final int shiftDown) {
        return place(drawContext, coreSettings, contentWidth, contentHeight, shiftDown, true);
    }

    static Origin place(
            final GuiGraphicsExtractor drawContext,
            final CoreSettings coreSettings,
            final int contentWidth,
            final int contentHeight,
            final int shiftDown,
            final boolean hasBackdrop) {
        final int elementPadding = HudRendererLib.getPadding(coreSettings);
        final int posX = HudRenderer.getPosX(coreSettings, contentWidth);
        int posY = HudRenderer.getPosY(coreSettings, contentHeight) + shiftDown;
        switch (coreSettings.elementAnchor) {
            case BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT -> posY -= elementPadding * 2;
            case LEFT, CENTER, RIGHT -> posY -= elementPadding;
        }

        final ElementCorners corners =
                HudRenderer.getCornersWithPadding(
                        posX, posY, posX + contentWidth, posY + contentHeight, coreSettings);
        corners.bottom += elementPadding * 2;
        HudRenderer.setElementBounds(coreSettings, corners);
        if (hasBackdrop) {
            HudRenderer.renderBackdrop(drawContext, corners, coreSettings);
        }

        return new Origin(posX, posY);
    }
}
