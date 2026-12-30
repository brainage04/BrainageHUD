package io.github.brainage04.brainagehud.legacy;

import io.github.brainage04.brainagehud.shared.HudNumbers;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Java 8 pixel and formatting rules shared by the Forge renderers. All calls on the client thread. */
public final class HudLayout {
    private static final String[] LEVELS = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private static final String[] DIRECTIONS = {
        "S (+Z)", "SW (-X, +Z)", "W (-X)", "NW (-X, -Z)",
        "N (-Z)", "NE (+X, -Z)", "E (+X)", "SE (+X, +Z)"
    };
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("E dd MMM yyyy");
    private static final DateTimeFormatter TIME_12 = DateTimeFormatter.ofPattern("hh:mm:ss a");
    private static final DateTimeFormatter TIME_24 = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter ZONE = DateTimeFormatter.ofPattern("z '(UTC 'xxx')'");
    private static final Pattern SECTIONS = Pattern.compile("\\bC:\\s*(\\d+)\\s*/\\s*(\\d+)");
    private static final Pattern ENTITIES = Pattern.compile("\\bE:\\s*(\\d+)\\s*/\\s*(\\d+)");

    private HudLayout() {}

    /** Legacy default ASCII has one extra column per parenthesis. Call only for the stock font. */
    public static int stockAdvance(char glyph, int original) {
        return original == 5 && (glyph == '(' || glyph == ')') ? 4 : original;
    }

    public static int inset(int padding) {
        return padding * 2;
    }

    public static int lineHeight(int padding) {
        return 9 + padding;
    }

    // FontRenderer includes the blank column after the last glyph and two rows below its ink.
    public static int textWidth(int width, int padding) {
        return width + 2 * inset(padding) - 1;
    }

    public static int textHeight(int count, int padding) {
        return count * lineHeight(padding) - padding - 2 + 2 * inset(padding);
    }

    /** Axis ordinal 0 = start, 1 = centre, 2 = end. */
    public static int align(int axisOrdinal, int contentWidth, int lineWidth) {
        int free = contentWidth - lineWidth;
        return axisOrdinal == 2 ? free : axisOrdinal == 1 ? Math.floorDiv(free, 2) : 0;
    }

    public static int linkedX(String side, int axisOrdinal, int left, int width, int childWidth, int gap) {
        if ("LEFT".equals(side)) return left - childWidth - gap;
        if ("RIGHT".equals(side)) return left + width + gap;
        return left + align(axisOrdinal, width, childWidth);
    }

    public static int linkedY(String side, int axisOrdinal, int top, int height, int childHeight, int gap) {
        if ("ABOVE".equals(side)) return top - childHeight - gap;
        if ("BELOW".equals(side)) return top + height + gap;
        return top + align(axisOrdinal, height, childHeight);
    }

    public static int backdropAlpha(int percent) {
        return Math.round(clamp(percent, 0, 100) * 255 / 100f);
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static String level(int level) {
        return level >= 1 && level <= LEVELS.length ? LEVELS[level - 1] : Integer.toString(level);
    }

    static String duration(int ticks) {
        // A capped legacy potion packet doesn't reveal how much longer the effect lasts.
        if (ticks < 0) return "**:**";
        int seconds = ticks / 20, minutes = seconds / 60;
        String time = minutes < 60 ? Integer.toString(minutes)
                : minutes / 60 + (minutes % 60 < 10 ? ":0" : ":") + minutes % 60;
        return time + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
    }

    public static String decimal(double value, int places) {
        return HudNumbers.format(value, places);
    }

    public static String yawLabel(float yaw) {
        float wrapped = ((yaw + 22.5f) % 360f + 360f) % 360f;
        return DIRECTIONS[(int) (wrapped / 45f)];
    }

    public static String chunk(double coord) {
        int local = (int) Math.floor(coord) & 15;
        return (local < 10 ? "[0" : "[") + local + "]";
    }

    public static String sectionCount(String debug) {
        return count(SECTIONS, "C: ", debug);
    }

    public static String entityCount(String debug) {
        return count(ENTITIES, "E: ", debug);
    }

    private static String count(Pattern pattern, String prefix, String debug) {
        if (debug == null) return "";
        Matcher match = pattern.matcher(debug);
        return match.find() ? prefix + match.group(1) + "/" + match.group(2) : "";
    }

    public static String date(ZonedDateTime now) {
        return DATE.format(now);
    }

    public static String time(ZonedDateTime now, boolean twelveHour) {
        return (twelveHour ? TIME_12 : TIME_24).format(now).replace("am", "AM").replace("pm", "PM");
    }

    public static String timezone(ZonedDateTime now) {
        return ZONE.format(now);
    }
}
