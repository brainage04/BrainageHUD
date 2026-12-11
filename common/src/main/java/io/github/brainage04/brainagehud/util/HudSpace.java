package io.github.brainage04.brainagehud.util;

import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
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

    static final int MAX_FIT_PASSES = 8;

    private HudSpace() {}

    /**
     * The widest text, in GUI units, an element anchored at {@code anchor} may have in a band of
     * the screen. The element's backdrop reaches {@code 2 * padding} past its text on each side.
     * Only the neighbours that overlap the band vertically and lie ahead of the element in the
     * direction its text grows are considered. A centred element grows both ways, so its text is as
     * wide as the tighter side allows twice over.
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
            final Iterable<? extends ElementCorners> neighbours) {
        final int backdropPadding = padding * 2;
        final int width =
                switch (anchor) {
                    case TOP_RIGHT, RIGHT, BOTTOM_RIGHT -> {
                        final int textRight = x + screenWidth - backdropPadding;
                        int textLeft = backdropPadding;
                        for (ElementCorners corners : neighbours) {
                            if (overlapsBand(corners, bandTop, bandBottom)
                                    && corners.right <= textRight) {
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
                        for (ElementCorners corners : neighbours) {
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
                            }
                        }
                        yield halfWidth * 2;
                    }
                    default -> {
                        final int textLeft = x + backdropPadding;
                        int textRight = screenWidth - backdropPadding;
                        for (ElementCorners corners : neighbours) {
                            if (overlapsBand(corners, bandTop, bandBottom)
                                    && corners.left >= textLeft) {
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
     * The widest text a panel of {@code lineCount} lines may have, from its own height and where
     * its top lands, or {@code configuredMaxWidth} when that is positive and narrower.
     *
     * @param posYForHeight the top of the text for a panel of the given height
     */
    public static int panelWidth(
            final EnumElementAnchor anchor,
            final int x,
            final int padding,
            final int lineHeight,
            final int lineCount,
            final int screenWidth,
            final int configuredMaxWidth,
            final IntUnaryOperator posYForHeight,
            final Iterable<? extends ElementCorners> neighbours) {
        final int height = (lineHeight + padding) * Math.max(1, lineCount) + padding;
        final int top = posYForHeight.applyAsInt(height) - padding * 2;
        final int room =
                availableWidth(
                        anchor,
                        x,
                        padding,
                        screenWidth,
                        top,
                        top + height + padding * 2,
                        neighbours);

        return configuredMaxWidth > 0 ? Math.min(room, configuredMaxWidth) : room;
    }

    /**
     * Builds an element's lines for a text width, then rebuilds them for the width that their own
     * height leaves, until the two agree. Wrapping makes the element taller, which can bring more
     * neighbours into its band and narrow it further, so the width only ever shrinks and the passes
     * end after at most {@link #MAX_FIT_PASSES}.
     *
     * @param build the lines for a text width
     * @param widthForLines the text width available to an element of the given number of lines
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
            final int fitted = Math.min(width, widthForLines.applyAsInt(size.applyAsInt(lines)));
            if (fitted == width) {
                break;
            }
            width = fitted;
            lines = build.apply(width);
        }

        return lines;
    }

    private static boolean overlapsBand(
            final ElementCorners corners, final int bandTop, final int bandBottom) {
        return corners.right > corners.left
                && corners.bottom > corners.top
                && corners.top < bandBottom
                && corners.bottom > bandTop;
    }
}
