package io.github.brainage04.brainagehud.util;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

/**
 * Works out how wide a HUD element's text may be before its backdrop would touch another element
 * that sits in the same band of the screen.
 */
public final class HudSpace {
    static final int ELEMENT_GAP = 4;

    /** Below this much room an element that wraps its text is better left out than squeezed. */
    public static final int MIN_TEXT_WIDTH = 64;

    /** Returned by {@code widthForLines} in {@link #fit} to stop without another rebuild. */
    public static final int STOP_FIT = -1;

    static final int MAX_FIT_PASSES = 8;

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
                                textLeft =
                                        Math.max(
                                                textLeft,
                                                corners.right + ELEMENT_GAP + backdropPadding);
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
                                                halfWidth,
                                                corners.left
                                                        - ELEMENT_GAP
                                                        - backdropPadding
                                                        - centre);
                            } else if (corners.right <= centre) {
                                halfWidth =
                                        Math.min(
                                                halfWidth,
                                                centre
                                                        - corners.right
                                                        - ELEMENT_GAP
                                                        - backdropPadding);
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
                                textRight =
                                        Math.min(
                                                textRight,
                                                corners.left - ELEMENT_GAP - backdropPadding);
                            }
                        }
                        yield textRight - textLeft;
                    }
                };

        return Math.max(0, width);
    }

    /**
     * The height of a text panel of {@code lineCount} lines, in GUI units, matching {@link
     * HudRenderer#renderElement}.
     */
    public static int panelHeight(final int lineHeight, final int padding, final int lineCount) {
        return (lineHeight + padding) * Math.max(1, lineCount) + padding;
    }

    /**
     * The widest text a panel of {@code lineCount} lines may have, from its own height and where
     * {@link HudRenderer#getPosY} places its top, or {@code configuredMaxWidth} when that is
     * positive and narrower.
     */
    public static int panelWidth(
            final CoreSettings coreSettings,
            final int padding,
            final int lineHeight,
            final int lineCount,
            final int screenWidth,
            final int configuredMaxWidth,
            final List<? extends ElementCorners> neighbours) {
        final int height = panelHeight(lineHeight, padding, lineCount);
        return panelWidth(
                coreSettings.elementAnchor,
                coreSettings.x,
                padding,
                height,
                HudRenderer.getPosY(coreSettings, height),
                screenWidth,
                configuredMaxWidth,
                neighbours);
    }

    /**
     * The widest text a panel of {@code height} GUI units placed at {@code posY} may have, or
     * {@code configuredMaxWidth} when that is positive and narrower.
     */
    public static int panelWidth(
            final EnumElementAnchor anchor,
            final int x,
            final int padding,
            final int height,
            final int posY,
            final int screenWidth,
            final int configuredMaxWidth,
            final List<? extends ElementCorners> neighbours) {
        final int top = posY - padding * 2;
        final int room =
                availableWidth(
                        anchor,
                        x,
                        padding,
                        screenWidth,
                        top,
                        top + height + padding * 2,
                        neighbours);

        return clampToConfiguredMax(room, configuredMaxWidth);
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

    /** Fills {@code neighbours} with the bounds the other enabled elements were last drawn at. */
    public static void collectNeighbours(
            final CoreSettings coreSettings, final List<ElementCorners> neighbours) {
        neighbours.clear();

        final int elementCount = HudRenderer.REGISTERED_ELEMENTS.size();
        for (int i = 0; i < elementCount; i++) {
            final CoreSettings other =
                    HudRenderer.REGISTERED_ELEMENTS.get(i).getElementConfig().getCoreSettings();
            final CoreSettingsElement bounds =
                    HudElementEditor.CORE_SETTINGS_ELEMENTS.get(other.elementId);
            if (other.elementId != coreSettings.elementId && other.enabled && bounds != null) {
                neighbours.add(bounds.corners);
            }
        }
    }

    /**
     * The first top at or below {@code top} where a box between {@code left} and {@code right}
     * clears every neighbour.
     */
    public static int firstFreeTop(
            final int left,
            final int right,
            final int top,
            final int height,
            final List<? extends ElementCorners> neighbours) {
        final int neighbourCount = neighbours.size();
        int freeTop = top;
        for (int i = 0; i < neighbourCount; i++) {
            final ElementCorners corners = neighbours.get(i);
            if (corners.left < right
                    && corners.right > left
                    && overlapsBand(corners, freeTop, freeTop + height)) {
                freeTop = corners.bottom;
                // the new place may reach a neighbour that the old one cleared
                i = -1;
            }
        }
        return freeTop;
    }

    /** How far down a box that starts at {@code top} can grow before a neighbour or the edge. */
    public static int freeBottom(
            final int left,
            final int right,
            final int top,
            final int screenHeight,
            final List<? extends ElementCorners> neighbours) {
        final int neighbourCount = neighbours.size();
        int bottom = screenHeight;
        for (int i = 0; i < neighbourCount; i++) {
            final ElementCorners corners = neighbours.get(i);
            if (corners.left < right
                    && corners.right > left
                    && overlapsBand(corners, top, bottom)) {
                bottom = corners.top;
            }
        }
        return bottom;
    }

    private static boolean overlapsBand(
            final ElementCorners corners, final int bandTop, final int bandBottom) {
        return corners.right > corners.left
                && corners.bottom > corners.top
                && corners.top < bandBottom
                && corners.bottom > bandTop;
    }
}
