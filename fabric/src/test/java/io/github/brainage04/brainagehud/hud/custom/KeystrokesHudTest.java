package io.github.brainage04.brainagehud.hud.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.KeystrokesHudConfig;
import io.github.brainage04.hudrendererlib.config.overrides.core.IntegerOverride;
import org.junit.jupiter.api.Test;

class KeystrokesHudTest {
    private static final int GLOBAL_PADDING = 2;
    private static final int LINE_HEIGHT = 9;

    @Test
    void aCapitalInAnOddCapHasEqualGapsOnBothAxes() {
        int ink = 5;
        int advance = ink + 1;
        int left = KeystrokesHud.labelX(KeystrokesHud.KEY_SIZE, advance);
        int top = KeystrokesHud.labelY(KeystrokesHud.KEY_SIZE, LINE_HEIGHT);

        assertEquals(left, KeystrokesHud.KEY_SIZE - ink - left);
        assertEquals(top, KeystrokesHud.KEY_SIZE - 7 - top);
    }

    @Test
    void anOddSpareSplitPutsTheExtraPixelOnTheRightAndBottom() {
        assertEquals(7, KeystrokesHud.labelX(20, 6));
        assertEquals(6, KeystrokesHud.labelY(20, LINE_HEIGHT));
        assertEquals(-1, KeystrokesHud.labelX(64, 67));
    }

    @Test
    void theSpaceBarAndTheClicksRowCentreTheirLabelsAtAnyPadding() {
        // Space bar "_____" is 30 wide and the clicks row "0 | 0 CPS" is 44: odd ink in an odd row.
        for (int padding = 0; padding <= 6; padding++) {
            int row = KeystrokesHud.rowWidth(KeystrokesHud.KEY_SIZE, padding);
            for (int advance : new int[] {30, 44}) {
                int left = KeystrokesHud.labelX(row, advance);
                assertEquals(left, row - (advance - 1) - left, "padding " + padding + ", advance " + advance);
            }
        }
    }

    @Test
    void theRightMouseButtonIsTheLeftOneOrOnePixelWiderAtAnyPadding() {
        for (int padding = 0; padding <= 6; padding++) {
            int row = KeystrokesHud.rowWidth(KeystrokesHud.KEY_SIZE, padding);
            int left = KeystrokesHud.leftButtonWidth(KeystrokesHud.KEY_SIZE, padding);
            int right = row - left - padding;
            assertTrue(right == left || right == left + 1, "padding " + padding);
        }
    }

    @Test
    void theGlobalPaddingOf2GivesA32PixelLeftButtonInA67PixelRow() {
        assertEquals(67, KeystrokesHud.rowWidth(KeystrokesHud.KEY_SIZE, GLOBAL_PADDING));
        assertEquals(32, KeystrokesHud.leftButtonWidth(KeystrokesHud.KEY_SIZE, GLOBAL_PADDING));
    }

    @Test
    void theDefaultKeystrokesLayoutCentresLmbAndRmbExactly() {
        IntegerOverride padding = new KeystrokesHudConfig().coreSettings.elementOverrides.padding;
        assertTrue(padding.enabled);
        int row = KeystrokesHud.rowWidth(KeystrokesHud.KEY_SIZE, padding.value);
        int left = KeystrokesHud.leftButtonWidth(KeystrokesHud.KEY_SIZE, padding.value);
        int right = row - left - padding.value;
        int lmbAdvance = 18;

        assertEquals(3, padding.value);
        assertEquals(33, left);
        assertEquals(33, right);
        for (int button : new int[] {left, right}) {
            int margin = KeystrokesHud.labelX(button, lmbAdvance);
            assertEquals(margin, button - (lmbAdvance - 1) - margin);
        }
    }
}
