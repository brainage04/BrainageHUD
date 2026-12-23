package io.github.brainage04.brainagehud.hud;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;

class PositionHudTest {
    /** The second one is what Sodium 0.9.4 returns (RenderSectionManager.getChunksDebugString). */
    @Test
    void readsTheSectionCountsOfTheGameAndOfSodium() {
        assertSections("C: 87/2904 (s) D: 5, pC: 000", "87", "2904", " (s)");
        assertSections("C: 4353/9826 (Tree) D: 16", "4353", "9826", " (Tree)");
        assertSections("C: 87/2904 D: 5, null", "87", "2904", "");
    }

    private static void assertSections(
            final String statistics,
            final String rendered,
            final String total,
            final String culling) {
        final Matcher counts = PositionHud.SECTION_STATISTICS.matcher(statistics);
        assertTrue(counts.matches(), statistics);
        assertEquals(rendered, counts.group("rendered"));
        assertEquals(total, counts.group("total"));
        assertEquals(culling, counts.group("culling"));
    }

    @Test
    void labelsEachSectorCentre() {
        assertLabels(
                Map.of(
                        0.0F, "S (+Z)",
                        45.0F, "SW (-X, +Z)",
                        90.0F, "W (-X)",
                        135.0F, "NW (-X, -Z)",
                        180.0F, "N (-Z)",
                        -180.0F, "N (-Z)",
                        -135.0F, "NE (+X, -Z)",
                        -90.0F, "E (+X)",
                        -45.0F, "SE (+X, +Z)"));
    }

    @Test
    void switchesLabelsOnSectorBoundaries() {
        assertLabels(
                Map.of(
                        22.5F, "SW (-X, +Z)",
                        22.49F, "S (+Z)",
                        -22.5F, "S (+Z)",
                        -22.51F, "SE (+X, +Z)",
                        157.5F, "N (-Z)",
                        -157.51F, "N (-Z)"));
    }

    @Test
    void recognisesFarmingToolsByWholeWordsInTheirName() {
        assertTrue(PositionHud.isFarmingToolName("Melon Dicer 3.0"));
        assertTrue(PositionHud.isFarmingToolName("Euclid's Wheat Hoe"));
        assertTrue(PositionHud.isFarmingToolName("Cactus Knife"));
        assertTrue(PositionHud.isFarmingToolName("Rookie Axe"));
        assertFalse(PositionHud.isFarmingToolName("Diamond Pickaxe"));
        assertFalse(PositionHud.isFarmingToolName("Shovel"));
    }

    private static void assertLabels(final Map<Float, String> expectedLabels) {
        assertAll(
                expectedLabels.entrySet().stream()
                        .map(
                                expected ->
                                        () ->
                                                assertEquals(
                                                        expected.getValue(),
                                                        PositionHud.getYawString(expected.getKey()),
                                                        "yaw " + expected.getKey())));
    }
}
