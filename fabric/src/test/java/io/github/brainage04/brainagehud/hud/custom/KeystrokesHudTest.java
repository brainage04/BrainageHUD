package io.github.brainage04.brainagehud.hud.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.hud.basic.EntityHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.KeystrokesHudConfig;
import io.github.brainage04.brainagehud.hud.custom.KeystrokesHud.KeyStrokesItem;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.overrides.core.IntegerOverride;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class KeystrokesHudTest {
    private static final int GLOBAL_PADDING = 2;
    private static final int LINE_HEIGHT = 9;
    private static final int CAPITAL_INK_ROWS = 7;
    private static final String CPS = "0 | 0 CPS";

    /** The default font's advances of the labels the HUD draws. */
    private static final Map<String, Integer> ADVANCE =
            Map.of("W", 6, "A", 6, "S", 6, "D", 6, "_____", 30, "LMB", 18, "RMB", 18, CPS, 44);

    private static KeystrokesHudConfig config(final int padding) {
        final KeystrokesHudConfig config = new KeystrokesHudConfig();
        config.coreSettings.elementOverrides.padding = new IntegerOverride(true, padding);
        return config;
    }

    private static List<KeyStrokesItem> layout(final int padding) {
        return KeystrokesHud.layout(id -> null, config(padding), CPS);
    }

    private static List<KeyStrokesItem> defaultLayout() {
        return KeystrokesHud.layout(id -> null, new KeystrokesHudConfig(), CPS);
    }

    private static KeyStrokesItem item(final List<KeyStrokesItem> items, final String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst().orElseThrow();
    }

    private static int defaultPadding() {
        return HudRendererLib.getPadding(new KeystrokesHudConfig().coreSettings);
    }

    @Test
    void theDefaultPaddingIsTheKeystrokesOwnThree() {
        assertEquals(ConfigDefaults.KEYSTROKES_HUD_DEFAULT_KEY_PADDING, defaultPadding());
        assertEquals(3, defaultPadding());
    }

    @Test
    void theDefaultLayoutPlacesTheCapsOnA24PixelPitchSharingBothEdges() {
        final List<KeyStrokesItem> items = defaultLayout();

        assertEquals(24, item(items, "W").x());
        assertEquals(0, item(items, "W").y());
        assertEquals(0, item(items, "A").x());
        assertEquals(24, item(items, "A").y());
        assertEquals(48, item(items, "D").x());
        assertEquals(69, item(items, "_____").width());
        assertEquals(48, item(items, "_____").y());
        assertEquals(0, item(items, "LMB").x());
        assertEquals(33, item(items, "LMB").width());
        assertEquals(36, item(items, "RMB").x());
        assertEquals(33, item(items, "RMB").width());
        assertEquals(72, item(items, "LMB").y());
        assertEquals(96, item(items, CPS).y());
        for (String name : new String[] {"_____", "RMB", CPS}) {
            final KeyStrokesItem row = item(items, name);
            assertEquals(69, row.x() + row.width(), name + " right edge");
        }
        for (KeyStrokesItem each : items) {
            assertEquals(KeystrokesHud.KEY_SIZE, each.height());
        }
    }

    @Test
    void everyDefaultLabelIsCentredExactly() {
        for (KeyStrokesItem each : defaultLayout()) {
            final int advance = ADVANCE.get(each.name());
            final int left = KeystrokesHud.labelX(each.width(), advance);
            assertEquals(
                    left,
                    each.width() - (advance - 1) - left,
                    each.name() + " left and right margins");
        }
        for (String name : new String[] {"W", "A", "S", "D", "LMB", "RMB", CPS}) {
            final KeyStrokesItem each = item(defaultLayout(), name);
            final int top = KeystrokesHud.labelY(each.height(), LINE_HEIGHT);
            assertEquals(
                    top, each.height() - CAPITAL_INK_ROWS - top, name + " top and bottom margins");
        }
    }

    @Test
    void theGlobalPaddingKeepsTheRowsFlushAndTheLettersCentred() {
        final List<KeyStrokesItem> items = layout(GLOBAL_PADDING);

        assertEquals(67, item(items, "_____").width());
        assertEquals(32, item(items, "LMB").width());
        assertEquals(34, item(items, "RMB").x());
        assertEquals(33, item(items, "RMB").width());
        for (String name : new String[] {"_____", "RMB", CPS}) {
            final KeyStrokesItem row = item(items, name);
            assertEquals(67, row.x() + row.width(), name + " right edge");
        }
        final KeyStrokesItem lmb = item(items, "LMB");
        assertEquals(7, KeystrokesHud.labelX(lmb.width(), ADVANCE.get("LMB")));
    }

    @Test
    void everyPaddingKeepsTheRowsFlush() {
        for (int padding = 0; padding <= 6; padding++) {
            final List<KeyStrokesItem> items = layout(padding);
            final int row = 3 * KeystrokesHud.KEY_SIZE + 2 * padding;
            final KeyStrokesItem rmb = item(items, "RMB");
            assertEquals(row, rmb.x() + rmb.width(), "padding " + padding);
            assertEquals(row, item(items, CPS).width(), "padding " + padding);
        }
    }

    @Test
    void theTogglesAndTheClicksRowDecideWhichCapsExist() {
        final KeystrokesHudConfig mouse = config(3);
        mouse.showWasd = false;
        mouse.showSpace = false;
        final List<KeyStrokesItem> mouseOnly = KeystrokesHud.layout(id -> null, mouse, null);

        assertEquals(2, mouseOnly.size());
        assertEquals(0, item(mouseOnly, "LMB").y());
        assertEquals(8, layout(3).size());
    }

    @Test
    void aCapitalInAnOddCapHasEqualGapsOnBothAxes() {
        final int ink = 5;
        final int left = KeystrokesHud.labelX(KeystrokesHud.KEY_SIZE, ink + 1);
        final int top = KeystrokesHud.labelY(KeystrokesHud.KEY_SIZE, LINE_HEIGHT);

        assertEquals(left, KeystrokesHud.KEY_SIZE - ink - left);
        assertEquals(top, KeystrokesHud.KEY_SIZE - CAPITAL_INK_ROWS - top);
    }

    @Test
    void anOddSpareSplitPutsTheExtraPixelOnTheRightAndBottom() {
        assertEquals(7, KeystrokesHud.labelX(20, 6));
        assertEquals(6, KeystrokesHud.labelY(20, LINE_HEIGHT));
        assertEquals(-1, KeystrokesHud.labelX(64, 67));
        assertEquals(-2, KeystrokesHud.labelX(64, 68));
    }

    @Test
    void defaultTopRightHighlightBoxesClearKeystrokesAndEntityHud() {
        final ModConfig config = new ModConfig();
        final HudRendererLibConfig libConfig = new HudRendererLibConfig();
        final int globalPadding = libConfig.elementPadding;
        final int keystrokesPadding = defaultPadding();
        final List<KeyStrokesItem> items = defaultLayout();
        final KeyStrokesItem last = items.getLast();
        final int keystrokesContentWidth = last.x() + last.width();
        final int keystrokesContentHeight = last.y() + last.height();

        assertEquals(
                EnumElementAnchor.TOP_RIGHT,
                config.keystrokesHudConfig.coreSettings.elementAnchor);
        assertEquals(
                EnumElementAnchor.TOP_RIGHT, config.dateTimeHudConfig.coreSettings.elementAnchor);
        assertEquals(
                EnumElementAnchor.TOP_RIGHT, config.entityHudConfig.coreSettings.elementAnchor);
        assertEquals(
                EnumElementAnchor.TOP_RIGHT, config.motionHudConfig.coreSettings.elementAnchor);
        assertFalse(config.dateTimeHudConfig.coreSettings.elementOverrides.padding.enabled);
        assertFalse(config.entityHudConfig.coreSettings.elementOverrides.padding.enabled);
        assertFalse(config.motionHudConfig.coreSettings.elementOverrides.padding.enabled);

        final EntityHudConfig entity = config.entityHudConfig;
        final int entityLines =
                1
                        + (entity.showCreatures ? 1 : 0)
                        + (entity.showWaterCreatures ? 1 : 0)
                        + (entity.showAmbient ? 1 : 0)
                        + (entity.showMonsters ? 1 : 0)
                        + (entity.showOthers ? 1 : 0);

        // CustomHudLayout.place expands every side of the content by 2 * elementPadding.
        final int keystrokesLeftOffset =
                config.keystrokesHudConfig.coreSettings.x
                        - keystrokesContentWidth
                        - keystrokesPadding * 4;
        final int keystrokesBottom =
                config.keystrokesHudConfig.coreSettings.y
                        + keystrokesContentHeight
                        + keystrokesPadding * 4;

        // HudRenderer.renderElement places TOP_RIGHT right edge at screenWidth + x and top at y.
        final int dateTimeRightOffset = config.dateTimeHudConfig.coreSettings.x;
        final int entityTop = config.entityHudConfig.coreSettings.y;
        final int entityBottom =
                entityTop
                        + HudSpace.panelHeight(LINE_HEIGHT, globalPadding, entityLines)
                        + globalPadding * 2;
        final int motionTop = config.motionHudConfig.coreSettings.y;

        assertTrue(dateTimeRightOffset < keystrokesLeftOffset);
        assertEquals(libConfig.screenMargin, keystrokesLeftOffset - dateTimeRightOffset);
        assertTrue(keystrokesBottom < entityTop);
        assertEquals(libConfig.screenMargin, entityTop - keystrokesBottom);
        assertTrue(entityBottom < motionTop);
        assertEquals(libConfig.screenMargin, motionTop - entityBottom);
    }
}
