package io.github.brainage04.brainagehud.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainagehud.shared.HudNumbers;
import java.text.DecimalFormatSymbols;
import org.junit.jupiter.api.Test;

class MathUtilsTest {
    // the HUD formats with the player's locale, so the expectations use its decimal separator
    private static final char SEPARATOR = DecimalFormatSymbols.getInstance().getDecimalSeparator();

    @Test
    void keepsFractionAtWorldBorderCoordinates() {
        assertEquals("29999984" + SEPARATOR + "37", HudNumbers.format(29_999_984.37D, 2));
        assertEquals("-1000000" + SEPARATOR + "3", HudNumbers.format(-1_000_000.34D, 1));
    }

    @Test
    void padsToExactlyTheRequestedPlaces() {
        assertEquals("1" + SEPARATOR + "50", HudNumbers.format(1.5D, 2));
    }

    @Test
    void zeroPlacesHasNoTrailingSeparator() {
        assertEquals("5", HudNumbers.format(5.4D, 0));
    }

    @Test
    void outOfRangePlacesAreClampedInsteadOfThrowing() {
        assertEquals("5", HudNumbers.format(5.4D, -1));
        assertEquals(
                "1" + SEPARATOR + "0".repeat(HudNumbers.MAX_DECIMAL_PLACES),
                HudNumbers.format(1.0D, HudNumbers.MAX_DECIMAL_PLACES + 5));
    }
}
