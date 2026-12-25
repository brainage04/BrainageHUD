package io.github.brainage04.brainagehud.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.hud.core.LinkedLayout;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Goes through every combination of elements that are on and off, on usual and small screens and
 * with short and long contents, and fails when the boxes of two elements overlap, when one leaves
 * the screen, or when the elements of a side do not share their edges.
 */
class DefaultLayoutTest {
    private static final int MARGIN = 5;
    private static final int LINE = 11;
    private static final int LINES_PADDING = 4;
    private static final int LEAST_LINES = 3;

    /** 1920x1080 at GUI scale 2, 3 and 4, and 1280x720 at 3. */
    private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {427, 240}};

    private static final int HALF_HOTBAR = 91;
    private static final int HOTBAR_SLOT = 20;
    private static final int ENCHANT_LEAST_WIDTH = 68;

    /** A quarter of the screen, where the long names of the lists are cut. */
    private static final int SIDE = -1;

    private final ModConfig config = new ModConfig();
    private final LinkedLayout layout = new LinkedLayout();
    private final List<Element> elements = new ArrayList<>();
    private final List<String> faults = new ArrayList<>();

    private Element enchantInfo;
    private Element armourInfo;
    private Element subtitles;

    /** An element with its size in short and in long. */
    private static final class Element extends LinkedLayout.Node {
        private final int[] widths;
        private final int[] heights;
        private final boolean isList;

        /** The size that it grows to at its place, or 0. */
        private int grownWidth;

        private int grownHeight;

        private @Nullable Element linkTarget;

        private Element(
                final CoreSettings settings,
                final int[] widths,
                final int[] heights,
                final boolean isList) {
            super(settings);
            this.widths = widths;
            this.heights = heights;
            this.isList = isList;
        }

        @Override
        protected int leastHeight(final int fullHeight) {
            return this.isList ? Math.min(fullHeight, lines(LEAST_LINES)) : fullHeight;
        }

        @Override
        protected int heightWithin(final int fullHeight, final int maxHeight) {
            return this.isList
                    ? Math.min(fullHeight, lines((maxHeight - LINES_PADDING) / LINE))
                    : fullHeight;
        }

        @Override
        public int right() {
            return this.grownWidth == 0 ? super.right() : this.left() + this.grownWidth;
        }

        @Override
        public int bottom() {
            return this.grownHeight == 0 ? super.bottom() : this.top() + this.grownHeight;
        }

        private String name() {
            return this.settings().elementName;
        }

        private boolean overlaps(final Element other) {
            return this.left() < other.right()
                    && other.left() < this.right()
                    && this.top() < other.bottom()
                    && other.top() < this.bottom();
        }

        @Override
        public String toString() {
            return "%s %d,%d %d,%d"
                    .formatted(this.name(), this.left(), this.top(), this.right(), this.bottom());
        }
    }

    private static int lines(final int count) {
        return LINE * count + LINES_PADDING;
    }

    private Element add(
            final CoreSettings settings,
            final int leaveOutOrder,
            final boolean isList,
            final int[] widths,
            final int[] heights) {
        // some are off by default, and the test switches them by what they show
        settings.enabled = true;
        settings.leaveOutOrder = leaveOutOrder;
        final Element element = new Element(settings, widths, heights, isList);
        this.elements.add(element);
        this.layout.add(element);
        return element;
    }

    private Element text(
            final CoreSettings settings,
            final int leaveOutOrder,
            final int[] widths,
            final int[] lineCounts) {
        return this.add(
                settings,
                leaveOutOrder,
                false,
                widths,
                new int[] {lines(lineCounts[0]), lines(lineCounts[1])});
    }

    private void list(
            final CoreSettings settings,
            final int leaveOutOrder,
            final int[] widths,
            final int[] lineCounts) {
        this.add(
                settings,
                leaveOutOrder,
                true,
                widths,
                new int[] {lines(lineCounts[0]), lines(lineCounts[1])});
    }

    /** Unlinked, their box would be much wider than what it shows. */
    @Test
    void shortNumbersHaveNoSpaceKeptForLongerOnes() {
        for (CoreSettings settings :
                List.of(
                        this.config.performanceHudConfig.coreSettings,
                        this.config.networkHudConfig.coreSettings,
                        this.config.reachHudConfig.coreSettings)) {
            assertEquals(
                    EnumNumberSpacingOverride.GLOBAL,
                    settings.elementOverrides.numberSpacing,
                    settings.elementName);
        }
        assertEquals(EnumNumberSpacing.OFF, new HudRendererLibConfig().numberSpacing);
    }

    @Test
    void noTwoBackdropsOverlapWithAnyElementsOnOrOff() {
        this.text(this.config.positionHudConfig.coreSettings, 0, of(93, 170), of(9, 9));
        this.text(this.config.performanceHudConfig.coreSettings, 2, of(50, 126), of(1, 5));
        this.text(this.config.networkHudConfig.coreSettings, 3, of(62, 70), of(2, 2));
        this.list(this.config.statusEffectHudConfig.coreSettings, 1, of(80, SIDE), of(3, 20));
        this.add(this.config.keystrokesHudConfig.coreSettings, 0, false, of(75, 75), of(121, 121));
        this.text(this.config.motionHudConfig.coreSettings, 2, of(118, 190), of(4, 4));
        this.list(this.config.entityHudConfig.coreSettings, 3, of(118, 124), of(7, 7));
        this.list(this.config.foodHudConfig.coreSettings, 1, of(68, SIDE), of(2, 20));
        this.list(this.config.projectileHudConfig.coreSettings, 0, of(78, SIDE), of(2, 6));
        // they grow from here into what is free
        this.subtitles =
                this.text(this.config.subtitlesHudConfig.coreSettings, 5, of(0, 0), of(1, 1));
        this.text(this.config.dateTimeHudConfig.coreSettings, 0, of(98, 98), of(3, 3));
        this.list(this.config.itemLogHudConfig.coreSettings, 4, of(90, SIDE), of(2, 10));
        this.enchantInfo =
                this.text(
                        this.config.enchantInfoHudConfig.coreSettings,
                        0,
                        of(120, Integer.MAX_VALUE),
                        of(2, 8));
        this.text(this.config.reachHudConfig.coreSettings, 0, of(64, 100), of(3, 3));
        this.text(this.config.fishingHudConfig.coreSettings, 0, of(110, 172), of(3, 3));
        this.text(this.config.toggleSprintHudConfig.coreSettings, 0, of(58, 106), of(1, 5));
        this.armourInfo =
                this.add(
                        this.config.armourInfoHudConfig.coreSettings,
                        0,
                        false,
                        of(24, 84),
                        of(33, 33));

        for (CoreSettings settings :
                List.of(
                        this.config.keystrokesHudConfig.coreSettings,
                        this.config.dateTimeHudConfig.coreSettings,
                        this.config.itemLogHudConfig.coreSettings,
                        this.config.subtitlesHudConfig.coreSettings)) {
            settings.keepsOwnWidth = true;
        }
        this.config.reachHudConfig.coreSettings.startsBelowCrosshair = true;
        this.config.fishingHudConfig.coreSettings.startsBelowCrosshair = true;
        for (Element element : this.elements) {
            element.linkTarget = this.linkTarget(element);
        }
        for (int[] screen : SCREENS) {
            for (int content = 0; content < 2; content++) {
                for (int on = 0; on < 1 << this.elements.size() && this.faults.size() < 20; on++) {
                    this.check(screen[0], screen[1], content, on);
                }
            }
        }
        assertEquals(List.of(), this.faults);

        this.check(SCREENS[1][0], SCREENS[1][1], 0, (1 << this.elements.size()) - 1);
        assertEquals(
                List.of(ConfigDefaults.ITEM_LOG_HUD),
                this.elements.stream()
                        .filter(element -> element != this.subtitles && !element.isDrawn())
                        .map(Element::name)
                        .toList(),
                "What does not fit at 1920x1080 and GUI scale 3");
    }

    private static int[] of(final int inShort, final int inLong) {
        return new int[] {inShort, inLong};
    }

    private void check(final int width, final int height, final int content, final int on) {
        for (int i = 0; i < this.elements.size(); i++) {
            final Element element = this.elements.get(i);
            if ((on >> i & 1) != 0) {
                element.show(
                        element.widths[content] == SIDE ? width / 4 : element.widths[content],
                        element.heights[content]);
            } else {
                element.hide();
            }
        }
        final int armourLeft = width / 2 + HALF_HOTBAR + HOTBAR_SLOT - 3;
        this.armourInfo.settings().offsetX =
                armourLeft - Math.floorDiv(width - this.armourInfo.widths[content], 2);
        if (this.enchantInfo.isDrawn()) {
            this.enchantInfo.show(ENCHANT_LEAST_WIDTH, lines(LEAST_LINES));
        }
        this.enchantInfo.grownWidth = 0;
        this.enchantInfo.grownHeight = 0;
        this.layout.arrange(width, height, MARGIN);
        final int subtitlesBit = 1 << this.elements.indexOf(this.subtitles);
        if ((on & subtitlesBit) != 0 && !this.subtitles.isDrawn()) {
            this.faults.add(
                    "%dx%d, %s: there is no place for the subtitles"
                            .formatted(width, height, Integer.toBinaryString(on)));
        }
        if (this.subtitles.isDrawn()) {
            // they look for free room from here, and SubtitlesScenario checks where they end
            final List<Element> shown = this.elements.stream().filter(Element::isDrawn).toList();
            this.subtitles.hide();
            this.layout.arrange(width, height, MARGIN);
            for (Element element : this.elements) {
                if (element.isDrawn() && !shown.contains(element)) {
                    this.faults.add(
                            "%dx%d, %s: the subtitles leave out %s"
                                    .formatted(width, height, Integer.toBinaryString(on), element));
                }
            }
        }
        if (this.enchantInfo.isDrawn()) {
            // it wraps its lines to the room beside it, or shows nothing, and moves no other
            this.enchantInfo.grownHeight = this.enchantInfo.heights[content];
            int room = width - this.enchantInfo.left();
            for (Element element : this.elements) {
                if (element != this.enchantInfo
                        && element.isDrawn()
                        && element.right() > this.enchantInfo.left()
                        && element.top() < this.enchantInfo.bottom()
                        && element.bottom() > this.enchantInfo.top()) {
                    room = Math.min(room, element.left() - this.enchantInfo.left());
                }
            }
            if (room < ENCHANT_LEAST_WIDTH) {
                this.enchantInfo.hide();
            } else {
                this.enchantInfo.grownWidth = Math.min(room, this.enchantInfo.widths[content]);
            }
        }
        final String where =
                "%dx%d, %s, %s: "
                        .formatted(
                                width,
                                height,
                                content == 0 ? "short" : "long",
                                Integer.toBinaryString(on));
        for (int i = 0; i < this.elements.size(); i++) {
            final Element element = this.elements.get(i);
            if (!element.isDrawn()) {
                continue;
            }
            this.checkEdges(where, element);
            if (element.left() < 0
                    || element.top() < 0
                    || element.right() > width
                    || element.bottom() > height) {
                this.faults.add(where + element + " leaves the screen");
            }
            for (Element other : this.elements.subList(i + 1, this.elements.size())) {
                if (other.isDrawn() && element.overlaps(other)) {
                    this.faults.add(where + element + " overlaps " + other);
                }
            }
        }
    }

    /** An element touches the nearest one that is drawn of those that it hangs on in one line. */
    private void checkEdges(final String where, final Element element) {
        final EnumLinkSide side = element.settings().link.side;
        Element next = element.linkTarget;
        while (next != null && !next.isDrawn() && next.settings().link.side == side) {
            next = next.linkTarget;
        }
        if (next == null || !next.isDrawn()) {
            return;
        }
        final boolean isAligned =
                switch (side) {
                    case BELOW -> element.top() == next.bottom() && isLevel(element, next);
                    case ABOVE -> element.bottom() == next.top() && isLevel(element, next);
                    case LEFT -> element.right() == next.left() && element.top() == next.top();
                    case RIGHT -> element.left() == next.right() && element.top() == next.top();
                    case NONE -> false;
                };
        if (!isAligned) {
            this.faults.add(where + element + " does not line up with " + next);
        }
    }

    /** Whether two elements above each other share both edges, or that of their side. */
    private static boolean isLevel(final Element element, final Element next) {
        return element.right() == next.right()
                && (element.left() == next.left() || element.settings().keepsOwnWidth);
    }

    private @Nullable Element linkTarget(final Element element) {
        final String name = element.settings().link.element;
        return this.elements.stream()
                .filter(other -> other.name().equals(name))
                .findFirst()
                .orElse(null);
    }
}
