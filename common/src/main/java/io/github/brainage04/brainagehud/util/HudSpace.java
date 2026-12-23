package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.hud.IYieldingHudElement;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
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
    static final int ELEMENT_GAP = 4;

    /**
     * Below this much room an element that wraps its text is better left out than squeezed. Enchant
     * Info has just enough next to the date in a GUI of 427x240 with a scoreboard.
     */
    public static final int MIN_TEXT_WIDTH = 60;

    /** Returned by {@code widthForLines} in {@link #fit} to stop without another rebuild. */
    public static final int STOP_FIT = -1;

    static final int MAX_FIT_PASSES = 8;

    /** Returned by {@link #shiftDown} when no place below has room. */
    public static final int NO_ROOM = -1;

    // The hotbar, the hearts 39 above the bottom and the armour 10 above those (26.3
    // Hud.java:575, 787-799). The game has no value to ask for them.
    private static final int BARS_WIDTH = 182;
    private static final int BARS_HEIGHT = 49;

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

    /**
     * Fills {@code neighbours} with the bounds the other enabled elements were last drawn at.
     * Elements that yield do so to those before them in the list, and an item log at the top to
     * everyone.
     */
    public static void collectNeighbours(
            final CoreSettings coreSettings, final List<ElementCorners> neighbours) {
        neighbours.clear();

        final ModConfig config = ConfigUtils.getConfig();
        final List<CoreSettings> yielding =
                List.of(
                        config.networkHudConfig.coreSettings,
                        config.statusEffectHudConfig.coreSettings,
                        config.motionHudConfig.coreSettings,
                        config.itemLogHudConfig.coreSettings);
        final int rank = yielding.indexOf(coreSettings);
        final int elementCount = HudRenderer.REGISTERED_ELEMENTS.size();
        for (int i = 0; i < elementCount; i++) {
            final CoreSettings other =
                    HudRenderer.REGISTERED_ELEMENTS.get(i).getElementConfig().getCoreSettings();
            final CoreSettingsElement bounds =
                    HudElementEditor.CORE_SETTINGS_ELEMENTS.get(other.elementId);
            if (other.elementId != coreSettings.elementId
                    && !(rank >= 0
                            && yielding.indexOf(other) > rank
                            && isAnchoredToTop(other.elementAnchor))
                    && !(other == config.itemLogHudConfig.coreSettings
                            && isAnchoredToTop(other.elementAnchor))
                    && other.enabled
                    && !other.hasNoRoom
                    && bounds != null) {
                neighbours.add(bounds.corners);
            }
        }
    }

    /**
     * How far down an element must start to clear the elements it yields to, or {@link #NO_ROOM}.
     */
    public static int shiftDown(
            final CoreSettings coreSettings, final int contentWidth, final int leastHeight) {
        if (!isAnchoredToTop(coreSettings.elementAnchor)) {
            return 0;
        }
        final List<ElementCorners> obstacles = new ArrayList<>();
        collectObstacles(coreSettings, obstacles);
        final int backdropPadding = HudRendererLib.getPadding(coreSettings) * 2;
        final int left = HudRenderer.getPosX(coreSettings, contentWidth) - backdropPadding;
        final int top = HudRenderer.getPosY(coreSettings, 0) - backdropPadding;
        final int height = backdropPadding + leastHeight;
        final int freeTop =
                firstFreeTop(
                        left, left + contentWidth + backdropPadding * 2, top, height, obstacles);
        return freeTop > top && freeTop + height > HudRenderer.getScaledHeight()
                ? NO_ROOM
                : freeTop - top;
    }

    /** How far below its setting an element is drawn, or above it when that is negative. */
    public static int drawnShift(final CoreSettingsElement element) {
        final CoreSettings coreSettings = element.coreSettings;
        final ElementCorners corners = element.corners;
        if (corners.right <= corners.left) {
            return 0;
        }
        return switch (coreSettings.elementAnchor) {
            case TOP_LEFT, TOP, TOP_RIGHT -> {
                final int top =
                        HudRenderer.getPosY(coreSettings, 0)
                                - HudRendererLib.getPadding(coreSettings) * 2;
                yield Math.max(0, corners.top - top);
            }
            case BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT ->
                    corners.bottom - HudRenderer.getScaledHeight() - coreSettings.y;
            default -> 0;
        };
    }

    /**
     * The content width that keeps an element at the side of the screen clear of {@code other}, or
     * 0 when nothing limits it or less than {@code least} is left.
     */
    public static int widthBeside(
            final CoreSettings coreSettings, final CoreSettings other, final int least) {
        final CoreSettingsElement element =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(other.elementId);
        if (!other.enabled || element == null || element.corners.right <= element.corners.left) {
            return 0;
        }
        final int backdrop = HudRendererLib.getPadding(coreSettings) * 4;
        final int width =
                switch (coreSettings.elementAnchor) {
                    case TOP_LEFT -> element.corners.left - coreSettings.x - backdrop;
                    case TOP_RIGHT ->
                            HudRenderer.getScaledWidth()
                                    + coreSettings.x
                                    - element.corners.right
                                    - backdrop;
                    default -> 0;
                };
        final boolean above =
                element.corners.bottom
                        <= HudRenderer.getPosY(coreSettings, 0)
                                - HudRendererLib.getPadding(coreSettings) * 2;
        return above || width < least ? 0 : width;
    }

    /** How far to the right of its setting an element is drawn. */
    public static int drawnShiftX(final CoreSettingsElement element) {
        final ElementCorners corners = element.corners;
        final int width = corners.right - corners.left;
        final int backdrop = HudRendererLib.getPadding(element.coreSettings) * 2;
        return width <= 0
                ? 0
                : corners.left
                        + backdrop
                        - HudRenderer.getPosX(element.coreSettings, width - backdrop * 2);
    }

    /** The width of the widest line and the height of the first {@code leastLines} lines. */
    public static IYieldingHudElement.Size textSize(
            final CoreSettings coreSettings, final TextList lines, final int leastLines) {
        final Font font = Minecraft.getInstance().font;
        return new IYieldingHudElement.Size(
                widestLine(lines),
                panelHeight(font.lineHeight, HudRendererLib.getPadding(coreSettings), leastLines));
    }

    private static int widestLine(final TextList lines) {
        final Font font = Minecraft.getInstance().font;
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }
        return width;
    }

    /** The neighbours and the game's own bars, which an element that grows down must clear. */
    public static void collectObstacles(
            final CoreSettings coreSettings, final List<ElementCorners> obstacles) {
        collectNeighbours(coreSettings, obstacles);
        final int centre = HudRenderer.getScaledWidth() / 2;
        final int bottom = HudRenderer.getScaledHeight();
        obstacles.add(
                new ElementCorners(
                        centre - BARS_WIDTH / 2,
                        bottom - BARS_HEIGHT,
                        centre + BARS_WIDTH / 2,
                        bottom));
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

    /**
     * The height an element's content may have above the next element below it. Only an element
     * that is anchored to the top grows towards one.
     */
    public static int heightAboveNext(final CoreSettings coreSettings, final int contentWidth) {
        if (!isAnchoredToTop(coreSettings.elementAnchor)) {
            return Integer.MAX_VALUE;
        }
        final List<ElementCorners> neighbours = new ArrayList<>();
        collectObstacles(coreSettings, neighbours);
        final int backdropPadding = HudRendererLib.getPadding(coreSettings) * 2;
        final int left = HudRenderer.getPosX(coreSettings, contentWidth) - backdropPadding;
        final int contentTop = HudRenderer.getPosY(coreSettings, 0);
        return freeBottom(
                        left,
                        left + contentWidth + backdropPadding * 2,
                        contentTop - backdropPadding,
                        HudRenderer.getScaledHeight(),
                        neighbours)
                - contentTop;
    }

    /**
     * The lines that fit above the next element, where the last one says how many are left out. The
     * first line and that count always stay.
     */
    public static TextList linesAboveNext(
            final CoreSettings coreSettings, final NumberLines lines) {
        final Font font = Minecraft.getInstance().font;
        final TextList all = lines.build();
        final int padding = HudRendererLib.getPadding(coreSettings);
        final int fitting =
                Math.max(
                        2,
                        (heightAboveNext(coreSettings, widestLine(all)) - padding)
                                / (font.lineHeight + padding));
        if (all.size() <= fitting) {
            return all;
        }
        shorten(lines, fitting);
        return lines.build();
    }

    /** Leaves {@code lineCount} lines, of which the last says how many are left out. */
    public static void shorten(final NumberLines lines, final int lineCount) {
        final int leftOut = lines.size() - lineCount + 1;
        if (leftOut > 1) {
            lines.truncate(lineCount - 1);
            lines.line("left out").text(leftOut(leftOut));
        }
    }

    public static ElementCorners corners(final CoreSettings coreSettings) {
        final CoreSettingsElement element =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(coreSettings.elementId);
        return element == null ? null : element.corners;
    }

    /** The height of the box around {@code lineCount} lines. */
    public static int boxHeight(final CoreSettings coreSettings, final int lineCount) {
        final int padding = HudRendererLib.getPadding(coreSettings);
        return padding * 2
                + panelHeight(Minecraft.getInstance().font.lineHeight, padding, lineCount);
    }

    public static Component leftOut(final int count) {
        return Component.literal("+%d more".formatted(count));
    }

    public static boolean isAnchoredToTop(final EnumElementAnchor anchor) {
        return switch (anchor) {
            case TOP_LEFT, TOP, TOP_RIGHT -> true;
            default -> false;
        };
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
                    && corners.top > top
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
