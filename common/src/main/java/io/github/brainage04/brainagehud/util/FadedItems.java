package io.github.brainage04.brainagehud.util;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Draws items with an alpha, which {@code GuiGraphicsExtractor.item} has no parameter for. */
public final class FadedItems {
    private static final int OPAQUE = 0xFF;

    private static int alpha = OPAQUE;

    private FadedItems() {}

    public static int alpha() {
        return alpha;
    }

    public static void draw(
            final GuiGraphicsExtractor graphics,
            final ItemStack stack,
            final int x,
            final int y,
            final int itemAlpha) {
        alpha = itemAlpha;
        try {
            graphics.item(stack, x, y);
        } finally {
            alpha = OPAQUE;
        }
    }
}
