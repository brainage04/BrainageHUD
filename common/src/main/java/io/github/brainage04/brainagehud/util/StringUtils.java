package io.github.brainage04.brainagehud.util;

import java.util.Locale;
import java.util.Set;

public class StringUtils {
    private static final int ASCII_CASE_BIT = 32;
    private static final int WORD_SEPARATOR_CAPACITY = 8;
    private static final Set<String> ACRONYMS =
            Set.of("HUD", "FPS", "RAM", "CPU", "GPU", "TPS", "WASD", "ID", "CPS");

    public static char toUpperCase(final char c) {
        if (c >= 'a' && c <= 'z') {
            return (char) (c & ~ASCII_CASE_BIT);
        }

        return c;
    }

    public static String pascalCaseToHumanReadable(final String input) {
        final StringBuilder output = new StringBuilder(input.length() + WORD_SEPARATOR_CAPACITY);
        int wordStart = 0;

        for (int i = 1; i <= input.length(); i++) {
            if (i == input.length() || (input.charAt(i) >= 'A' && input.charAt(i) <= 'Z')) {
                if (wordStart > 0) {
                    output.append(' ');
                }
                output.append(word(input.substring(wordStart, i)));
                wordStart = i;
            }
        }

        return output.toString();
    }

    private static String word(final String word) {
        final String upperCase = word.toUpperCase(Locale.ROOT);
        if (ACRONYMS.contains(upperCase)) {
            return upperCase;
        }
        if (upperCase.endsWith("S")
                && ACRONYMS.contains(upperCase.substring(0, upperCase.length() - 1))) {
            return upperCase.substring(0, upperCase.length() - 1) + "s";
        }

        return toUpperCase(word.charAt(0)) + word.substring(1);
    }
}
