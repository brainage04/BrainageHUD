package io.github.brainage04.brainagehud.hud.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.KeystrokesHudConfig;
import io.github.brainage04.brainagehud.hud.custom.KeystrokesHud.KeyStrokesItem;
import io.github.brainage04.hudrendererlib.HudRendererLib;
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

    private static KeystrokesHudConfig config(int padding) {
        KeystrokesHudConfig config = new KeystrokesHudConfig();
        config.coreSettings.elementOverrides.padding = new IntegerOverride(true, padding);
        return config;
    }

    private static List<KeyStrokesItem> layout(int padding) {
        return KeystrokesHud.layout(id -> null, config(padding), CPS);
    }

    private static List<KeyStrokesItem> defaultLayout() {
        return KeystrokesHud.layout(id -> null, new KeystrokesHudConfig(), CPS);
    }

    private static KeyStrokesItem item(List<KeyStrokesItem> items, String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst().orElseThrow();
    }

    private static int defaultPadding() {
        return HudRendererLib.getPadding(new KeystrokesHudConfig().coreSettings);
    }

    @Test
    void theDefaultPaddingIsTheKeystrokesOwnThree() {
        assertEquals(KeystrokesHudConfig.DEFAULT_KEY_PADDING, defaultPadding());
        assertEquals(3, defaultPadding());
    }

    @Test
    void theDefaultLayoutPlacesTheCapsOnA24PixelPitchSharingBothEdges() {
        List<KeyStrokesItem> items = defaultLayout();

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
            KeyStrokesItem row = item(items, name);
            assertEquals(69, row.x() + row.width(), name + " right edge");
        }
        for (KeyStrokesItem each : items) {
            assertEquals(KeystrokesHud.KEY_SIZE, each.height());
        }
    }

    @Test
    void everyDefaultLabelIsCentredExactly() {
        for (KeyStrokesItem each : defaultLayout()) {
            int advance = ADVANCE.get(each.name());
            int left = KeystrokesHud.labelX(each.width(), advance);
            assertEquals(
                    left, each.width() - (advance - 1) - left, each.name() + " left and right margins");
        }
        for (String name : new String[] {"W", "A", "S", "D", "LMB", "RMB", CPS}) {
            KeyStrokesItem each = item(defaultLayout(), name);
            int top = KeystrokesHud.labelY(each.height(), LINE_HEIGHT);
            assertEquals(top, each.height() - CAPITAL_INK_ROWS - top, name + " top and bottom margins");
        }
    }

    @Test
    void theGlobalPaddingKeepsTheRowsFlushAndTheLettersCentred() {
        List<KeyStrokesItem> items = layout(GLOBAL_PADDING);

        assertEquals(67, item(items, "_____").width());
        assertEquals(32, item(items, "LMB").width());
        assertEquals(34, item(items, "RMB").x());
        assertEquals(33, item(items, "RMB").width());
        for (String name : new String[] {"_____", "RMB", CPS}) {
            KeyStrokesItem row = item(items, name);
            assertEquals(67, row.x() + row.width(), name + " right edge");
        }
        KeyStrokesItem lmb = item(items, "LMB");
        assertEquals(7, KeystrokesHud.labelX(lmb.width(), ADVANCE.get("LMB")));
    }

    @Test
    void everyPaddingKeepsTheRowsFlush() {
        for (int padding = 0; padding <= 6; padding++) {
            List<KeyStrokesItem> items = layout(padding);
            int row = 3 * KeystrokesHud.KEY_SIZE + 2 * padding;
            KeyStrokesItem rmb = item(items, "RMB");
            assertEquals(row, rmb.x() + rmb.width(), "padding " + padding);
            assertEquals(row, item(items, CPS).width(), "padding " + padding);
        }
    }

    @Test
    void theTogglesAndTheClicksRowDecideWhichCapsExist() {
        KeystrokesHudConfig mouse = config(3);
        mouse.showWasd = false;
        mouse.showSpace = false;
        List<KeyStrokesItem> mouseOnly = KeystrokesHud.layout(id -> null, mouse, null);

        assertEquals(2, mouseOnly.size());
        assertEquals(0, item(mouseOnly, "LMB").y());
        assertEquals(8, layout(3).size());
    }

    @Test
    void aCapitalInAnOddCapHasEqualGapsOnBothAxes() {
        int ink = 5;
        int left = KeystrokesHud.labelX(KeystrokesHud.KEY_SIZE, ink + 1);
        int top = KeystrokesHud.labelY(KeystrokesHud.KEY_SIZE, LINE_HEIGHT);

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
}
