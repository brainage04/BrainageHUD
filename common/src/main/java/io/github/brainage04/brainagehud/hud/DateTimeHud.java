package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.DateTimeHudConfig;
import io.github.brainage04.brainagehud.shared.CaptureInputs;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public class DateTimeHud implements IBasicCoreHudElement<DateTimeHudConfig> {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("E dd MMM yyyy");
    private static final DateTimeFormatter TIME_12_HOUR = DateTimeFormatter.ofPattern("hh:mm:ss a");
    private static final DateTimeFormatter TIME_24_HOUR = DateTimeFormatter.ofPattern("HH:mm:ss");
    // "xxx" always prints an offset such as +00:00, whereas "XXX" prints "Z" for UTC
    private static final DateTimeFormatter TIMEZONE =
            DateTimeFormatter.ofPattern("z '(UTC 'xxx')'");

    @Override
    public TextList getLines() {
        final TextList lines = new TextList();
        final DateTimeHudConfig config = this.getElementConfig();
        // one timestamp for every line, so the date and time cannot straddle midnight
        final CaptureInputs capture = CaptureInputs.current;
        final ZonedDateTime now = capture == null ? ZonedDateTime.now() : capture.now;

        if (config.showDate) {
            lines.add(DATE.format(now));
        }

        if (config.showTime) {
            if (config.twelveHourFormat) {
                lines.add(TIME_12_HOUR.format(now).replace("am", "AM").replace("pm", "PM"));
            } else {
                lines.add(TIME_24_HOUR.format(now));
            }
        }

        if (config.showTimezone) {
            lines.add(TIMEZONE.format(now));
        }

        return lines;
    }

    /** The keys and the date stay level when the game's own HUD moves them. */
    @Override
    public boolean keepsOwnWidth() {
        return true;
    }

    @Override
    public boolean movesAsRow() {
        return true;
    }

    @Override
    public DateTimeHudConfig getElementConfig() {
        return getConfig().dateTimeHudConfig;
    }
}
