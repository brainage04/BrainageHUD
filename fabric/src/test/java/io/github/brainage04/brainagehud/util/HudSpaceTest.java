package io.github.brainage04.brainagehud.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HudSpaceTest {
    private static final int SCREEN_WIDTH = 640;
    private static final int PADDING = 2;
    private static final int BAND_TOP = 9;
    private static final int BAND_BOTTOM = 40;

    // Thomas's layout at GUI scale 3: the clock's backdrop starts at x=466, the keystrokes sit at
    // the right edge below it, and an empty element reports -1 on every side
    private static final ElementCorners CLOCK = new ElementCorners(466, 5, 559, 21);
    private static final ElementCorners KEYSTROKES_BELOW = new ElementCorners(570, 200, 635, 260);
    private static final ElementCorners EMPTY = new ElementCorners();

    private static int leftAnchored(final ElementCorners... neighbours) {
        return HudSpace.availableWidth(
                EnumElementAnchor.TOP_LEFT,
                150,
                PADDING,
                SCREEN_WIDTH,
                BAND_TOP,
                BAND_BOTTOM,
                List.of(neighbours));
    }

    @Test
    void leftAnchoredPanelStopsAtTheClockInItsBand() {
        // text starts at 150 + 4, its backdrop ends 4 + 4 before the clock's
        assertEquals(466 - 4 - 4 - 154, leftAnchored(CLOCK, KEYSTROKES_BELOW, EMPTY));
    }

    @Test
    void noNeighbourLeavesTheRoomToTheScreenEdge() {
        assertEquals(SCREEN_WIDTH - 4 - 154, leftAnchored(KEYSTROKES_BELOW, EMPTY));
    }

    @Test
    void neighbourBehindThePanelIsIgnored() {
        assertEquals(SCREEN_WIDTH - 4 - 154, leftAnchored(new ElementCorners(5, 5, 100, 40)));
    }

    @Test
    void neighbourTouchingTheBandOnlyAtItsEdgeIsIgnored() {
        assertEquals(
                SCREEN_WIDTH - 4 - 154,
                leftAnchored(new ElementCorners(466, BAND_BOTTOM, 559, BAND_BOTTOM + 16)));
    }

    @Test
    void nearestNeighbourWins() {
        assertEquals(
                300 - 4 - 4 - 154,
                leftAnchored(CLOCK, new ElementCorners(300, 30, 400, 50), KEYSTROKES_BELOW));
    }

    @Test
    void crowdedPanelIsNeverWiderThanTheRoomThatIsLeft() {
        // 40 units of room: the text must stay clear of the neighbour at x=200
        assertEquals(200 - 4 - 4 - 154, leftAnchored(new ElementCorners(200, 5, 240, 21)));
    }

    @Test
    void panelWithNoRoomGetsZeroWidthAndIsBelowTheMinimum() {
        final int width = leftAnchored(new ElementCorners(160, 5, 200, 21));

        assertEquals(0, width);
        assertTrue(width < HudSpace.MIN_TEXT_WIDTH);
    }

    @Test
    void panelWidthUsesTheBandOfItsOwnHeight() {
        final ElementCorners below = new ElementCorners(300, 30, 400, 50);

        // one line reaches y=22, three lines reach y=44, which is where the neighbour starts
        assertEquals(482, panelWidth(1, 0, below));
        assertEquals(300 - 4 - 4 - 154, panelWidth(3, 0, below));
    }

    @Test
    void panelWidthIsLimitedByAPositiveConfiguredMaximum() {
        assertEquals(100, panelWidth(1, 100));
        assertEquals(482, panelWidth(1, 0));
        assertEquals(0, panelWidth(1, 100, new ElementCorners(160, 5, 200, 21)));
    }

    private static int panelWidth(
            final int lineCount, final int configuredMax, final ElementCorners... neighbours) {
        return HudSpace.panelWidth(
                EnumElementAnchor.TOP_LEFT,
                150,
                PADDING,
                HudSpace.panelHeight(9, PADDING, lineCount),
                9,
                SCREEN_WIDTH,
                configuredMax,
                List.of(neighbours));
    }

    @Test
    void leftAnchoredOverlappingOrStraddlingNeighbourLeavesZeroWidth() {
        assertEquals(0, leftAnchored(new ElementCorners(140, 5, 160, 21)));
        assertEquals(0, leftAnchored(new ElementCorners(151, 5, 153, 21)));
        assertEquals(0, leftAnchored(new ElementCorners(152, 5, 200, 21)));
        assertEquals(SCREEN_WIDTH - 4 - 154, leftAnchored(new ElementCorners(100, 5, 150, 21)));
    }

    @Test
    void rightAnchoredPanelStopsAtTheNeighbourToItsLeft() {
        final int width =
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP_RIGHT,
                        -5,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(new ElementCorners(100, 5, 200, 21)));

        // text ends at 640 - 5 - 4 = 631 and its backdrop starts 4 + 4 after the neighbour's end
        assertEquals(631 - (200 + 4 + 4), width);
    }

    @Test
    void rightAnchoredOverlappingOrStraddlingNeighbourLeavesZeroWidth() {
        assertEquals(
                0,
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP_RIGHT,
                        -5,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(new ElementCorners(625, 5, 640, 21))));
        assertEquals(
                0,
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP_RIGHT,
                        -5,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(new ElementCorners(600, 5, 633, 21))));
        assertEquals(
                631 - 4,
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP_RIGHT,
                        -5,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(new ElementCorners(635, 5, 640, 21))));
    }

    @Test
    void centredPanelIsLimitedByTheTighterSideTwice() {
        final int width =
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP,
                        0,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(new ElementCorners(400, 5, 500, 21)));

        assertEquals((400 - 4 - 4 - 320) * 2, width);
    }

    @Test
    void centredStraddlingNeighbourLeavesZeroWidth() {
        assertEquals(
                0,
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP,
                        0,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(new ElementCorners(300, 5, 340, 21))));
        assertEquals(
                0,
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP,
                        0,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(
                                new ElementCorners(300, 5, 340, 21),
                                new ElementCorners(450, 5, 500, 21))));
        assertEquals(
                (320 - 260 - 4 - 4) * 2,
                HudSpace.availableWidth(
                        EnumElementAnchor.TOP,
                        0,
                        PADDING,
                        SCREEN_WIDTH,
                        BAND_TOP,
                        BAND_BOTTOM,
                        List.of(new ElementCorners(100, 5, 260, 21))));
    }

    @Test
    void fitRebuildsUntilTheBandThatTheWrappedHeightReachesAgrees() {
        // one line leaves 300 units, but wrapping to 3 lines reaches a neighbour that leaves 200
        final List<Integer> builtWidths = new ArrayList<>();

        final List<String> lines =
                HudSpace.fit(
                        300,
                        width -> {
                            builtWidths.add(width);
                            return width >= 300
                                    ? List.of("a", "b", "c")
                                    : width >= 200 ? List.of("a", "b", "c", "d") : List.of("a");
                        },
                        count -> count >= 3 ? 200 : 300,
                        List::size);

        assertEquals(List.of(300, 200), builtWidths);
        assertEquals(4, lines.size());
    }

    @Test
    void fitKeepsTheFirstBuildWhenTheBandDoesNotGrow() {
        final List<Integer> builtWidths = new ArrayList<>();

        HudSpace.fit(
                300,
                width -> {
                    builtWidths.add(width);
                    return List.of("a", "b");
                },
                count -> 300,
                List::size);

        assertEquals(List.of(300), builtWidths);
    }

    @Test
    void fitStopsWithoutRebuildingWhenWidthForLinesReturnsStopFit() {
        final List<Integer> builtWidths = new ArrayList<>();

        final List<String> lines =
                HudSpace.fit(
                        300,
                        width -> {
                            builtWidths.add(width);
                            return List.of("a", "b", "c");
                        },
                        count -> HudSpace.STOP_FIT,
                        List::size);

        assertEquals(List.of(300), builtWidths);
        assertEquals(3, lines.size());
    }
}
