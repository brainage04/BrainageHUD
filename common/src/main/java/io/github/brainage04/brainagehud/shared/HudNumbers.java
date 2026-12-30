package io.github.brainage04.brainagehud.shared;

import java.text.DecimalFormat;

/** The HUD formats only on the render thread, with the player's locale. */
public final class HudNumbers {
    public static final int MAX_DECIMAL_PLACES = 6;
    public static final int PERCENT_SCALE = 100;
    private static final DecimalFormat[] FORMATS = new DecimalFormat[MAX_DECIMAL_PLACES + 1];

    private HudNumbers() {}

    public static String format(final double input, final int decimalPlaces) {
        final int places = Math.min(MAX_DECIMAL_PLACES, Math.max(0, decimalPlaces));
        DecimalFormat format = FORMATS[places];
        if (format == null) {
            format = new DecimalFormat();
            format.setGroupingUsed(false);
            format.setMinimumFractionDigits(places);
            format.setMaximumFractionDigits(places);
            FORMATS[places] = format;
        }
        return format.format(input);
    }
}
