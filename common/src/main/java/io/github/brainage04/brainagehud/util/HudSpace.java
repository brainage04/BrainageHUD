package io.github.brainage04.brainagehud.util;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * Works out how wide a HUD element's text may be before its backdrop would touch another element
 * that sits in the same band of the screen.
 */
public final class HudSpace {
    /**
     * Below this much room an element that wraps its text is better left out than squeezed. Enchant
     * Info has just enough next to the date in a GUI of 427x240 with a scoreboard.
     */
    public static final int MIN_TEXT_WIDTH = 60;

    /** Returned by {@code widthForLines} in {@link #fit} to stop without another rebuild. */
    public static final int STOP_FIT = -1;

    static final int MAX_FIT_PASSES = 8;

    /** An element at the side of the screen takes one part of this many. */
    private static final int SIDE_SHARE = 4;

    public static final String ELLIPSIS = "\u2026";

    // Hud.java:447 (26.3)
    private static final int CROSSHAIR_SIZE = 15;

    /** Reused on the render thread to avoid allocations every frame. */
    private static final ElementCorners CROSSHAIR = new ElementCorners();

    private HudSpace() {}

    /**
     * The widest text, in GUI units, an element anchored at {@code anchor} may have in a band of
     * the screen. The element's backdrop reaches {@code 2 * padding} past its text on each side.
     * Neighbours that overlap the band vertically and lie ahead of or overlap the element's
     * starting edge are considered. A centred element grows both ways, so its text is as wide as
     * the tighter side allows twice over, or {@code 0} when a neighbour straddles its centre.
     *
     * @param x the element's X coordinate setting
     * @param bandTop the top of the element's backdrop
     * @param bandBottom the bottom of the element's backdrop
     * @param neighbours the bounds other elements were last drawn at, empty ones included
     */
    public static int availableWidth(
            final EnumElementAnchor anchor,
            final int x,
            final int padding,
            final int screenWidth,
            final int bandTop,
            final int bandBottom,
            final List<? extends ElementCorners> neighbours) {
        final int backdropPadding = padding * 2;
        final int neighbourCount = neighbours.size();
        final int width =
                switch (anchor) {
                    case TOP_RIGHT, RIGHT, BOTTOM_RIGHT -> {
                        final int backdropRight = x + screenWidth;
                        final int textRight = backdropRight - backdropPadding;
                        int textLeft = backdropPadding;
                        for (int i = 0; i < neighbourCount; i++) {
                            final ElementCorners corners = neighbours.get(i);
                            if (overlapsBand(corners, bandTop, bandBottom)
                                    && corners.left < backdropRight) {
                                textLeft = Math.max(textLeft, corners.right + backdropPadding);
                            }
                        }
                        yield textRight - textLeft;
                    }
                    case TOP, CENTER, BOTTOM -> {
                        final int centre = x + screenWidth / 2;
                        int halfWidth = Math.min(centre, screenWidth - centre) - backdropPadding;
                        for (int i = 0; i < neighbourCount; i++) {
                            final ElementCorners corners = neighbours.get(i);
                            if (!overlapsBand(corners, bandTop, bandBottom)) {
                                continue;
                            }
                            if (corners.left >= centre) {
                                halfWidth =
                                        Math.min(
                                                halfWidth, corners.left - backdropPadding - centre);
                            } else if (corners.right <= centre) {
                                halfWidth =
                                        Math.min(
                                                halfWidth,
                                                centre - corners.right - backdropPadding);
                            } else {
                                halfWidth = 0;
                            }
                        }
                        yield halfWidth * 2;
                    }
                    default -> {
                        final int textLeft = x + backdropPadding;
                        int textRight = screenWidth - backdropPadding;
                        for (int i = 0; i < neighbourCount; i++) {
                            final ElementCorners corners = neighbours.get(i);
                            if (overlapsBand(corners, bandTop, bandBottom) && corners.right > x) {
                                textRight = Math.min(textRight, corners.left - backdropPadding);
                            }
                        }
                        yield textRight - textLeft;
                    }
                };

        return Math.max(0, width);
    }

    public static int clampToConfiguredMax(final int room, final int configuredMaxWidth) {
        return configuredMaxWidth > 0 ? Math.min(room, configuredMaxWidth) : room;
    }

    /**
     * Builds an element's lines for a text width, then rebuilds them for the width that their own
     * height leaves, until the two agree. Wrapping makes the element taller, which can bring more
     * neighbours into its band and narrow it further, so the width only ever shrinks and the passes
     * end after at most {@link #MAX_FIT_PASSES}.
     *
     * @param build the lines for a text width
     * @param widthForLines the text width available to an element of the given number of lines, or
     *     {@link #STOP_FIT} to stop without rebuilding
     * @param size the number of lines
     */
    public static <T> T fit(
            final int firstWidth,
            final IntFunction<T> build,
            final IntUnaryOperator widthForLines,
            final ToIntFunction<T> size) {
        int width = firstWidth;
        T lines = build.apply(width);

        for (int pass = 0; pass < MAX_FIT_PASSES; pass++) {
            final int nextWidth = widthForLines.applyAsInt(size.applyAsInt(lines));
            if (nextWidth < 0) {
                break;
            }
            final int fitted = Math.min(width, nextWidth);
            if (fitted == width) {
                break;
            }
            width = fitted;
            lines = build.apply(width);
        }

        return lines;
    }

    /**
     * Fills {@code neighbours} with the bounds that the other elements were last drawn at, without
     * those in the element's own stack, and with what the game draws itself.
     */
    public static void collectNeighbours(
            final CoreSettings coreSettings, final List<ElementCorners> neighbours) {
        neighbours.clear();
        for (int i = 0; i < HudRenderer.REGISTERED_ELEMENTS.size(); i++) {
            final CoreSettings other =
                    HudRenderer.REGISTERED_ELEMENTS.get(i).getElementConfig().getCoreSettings();
            final ElementCorners bounds = corners(other);
            if (other != coreSettings
                    && other.enabled
                    && !other.hasNoRoom
                    && bounds != null
                    && !HudRenderer.areStacked(coreSettings, other)) {
                neighbours.add(bounds);
            }
        }
        VanillaHud.collectDrawn(neighbours);
    }

    /** Adds the crosshair with the margin around it, for an element that grows towards it. */
    public static void addCrosshair(final List<ElementCorners> neighbours) {
        final int margin = screenMargin();
        CROSSHAIR.left = (HudRenderer.getScaledWidth() - CROSSHAIR_SIZE) / 2 - margin;
        CROSSHAIR.top = (HudRenderer.getScaledHeight() - CROSSHAIR_SIZE) / 2 - margin;
        CROSSHAIR.right = CROSSHAIR.left + CROSSHAIR_SIZE + margin * 2;
        CROSSHAIR.bottom = CROSSHAIR.top + CROSSHAIR_SIZE + margin * 2;
        neighbours.add(CROSSHAIR);
    }

    /** Whether the element is above or below another one in a stack. */
    public static boolean isStacked(final CoreSettings coreSettings) {
        for (int i = 0; i < HudRenderer.REGISTERED_ELEMENTS.size(); i++) {
            final CoreSettings other =
                    HudRenderer.REGISTERED_ELEMENTS.get(i).getElementConfig().getCoreSettings();
            if (other != coreSettings && HudRenderer.areStacked(coreSettings, other)) {
                return true;
            }
        }
        return false;
    }

    /** The most lines that a box of this height has room for. */
    public static int linesWithin(final CoreSettings coreSettings, final int boxHeight) {
        return HudRenderer.linesWithin(Minecraft.getInstance().font, boxHeight, coreSettings);
    }

    /** The widest text of an element at the side of the screen, which is a quarter of it. */
    public static int sideWidth(final CoreSettings coreSettings) {
        return HudRenderer.getScaledWidth() / SIDE_SHARE - HudRenderer.textPadding(coreSettings);
    }

    /** The name of a counted item, cut so that its list takes at most a quarter of the screen. */
    public static String shortName(final CoreSettings coreSettings, final String name) {
        return cut(
                name,
                sideWidth(coreSettings)
                        - InventoryCounter.roomForCount(Minecraft.getInstance().font));
    }

    public static String cut(final String name, final int width) {
        final Font font = Minecraft.getInstance().font;
        return font.width(name) <= width
                ? name
                : font.plainSubstrByWidth(name, width - font.width(ELLIPSIS)).strip() + ELLIPSIS;
    }

    /** Leaves {@code lineCount} lines, of which the last says how many are left out. */
    public static void shorten(final NumberLines lines, final int lineCount) {
        final int leftOut = lines.size() - lineCount + 1;
        if (leftOut > 1) {
            lines.truncate(lineCount - 1);
            lines.line("left out").text(leftOut(leftOut));
        }
    }

    public static int screenMargin() {
        return io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig().screenMargin;
    }

    public static ElementCorners corners(final CoreSettings coreSettings) {
        final CoreSettingsElement element =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(coreSettings.elementId);
        return element == null ? null : element.corners;
    }

    /** The height of the box around {@code lineCount} lines. */
    public static int boxHeight(final CoreSettings coreSettings, final int lineCount) {
        return HudRenderer.textBoxHeight(Minecraft.getInstance().font, lineCount, coreSettings);
    }

    public static Component leftOut(final int count) {
        return Component.literal("+%d more".formatted(count));
    }

    private static boolean overlapsBand(
            final ElementCorners corners, final int bandTop, final int bandBottom) {
        return corners.right > corners.left
                && corners.bottom > corners.top
                && corners.top < bandBottom
                && corners.bottom > bandTop;
    }
}
