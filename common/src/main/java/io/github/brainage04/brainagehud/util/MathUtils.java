package io.github.brainage04.brainagehud.util;

import java.text.DecimalFormat;

public class MathUtils {
    public static final int MAX_DECIMAL_PLACES = 6;
    public static final int PERCENT_SCALE = 100;

    // one format per precision, built on first use; HUD formatting only runs on the render thread
    private static final DecimalFormat[] FORMATS = new DecimalFormat[MAX_DECIMAL_PLACES + 1];

    public static String roundDecimalPlaces(final double input, final int decimalPlaces) {
        final int places = Math.clamp(decimalPlaces, 0, MAX_DECIMAL_PLACES);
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
