package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Lines of text in which every number has a column as wide as its widest value, so that no label
 * and no edge of the box moves when only a number changes.
 */
public final class FixedNumbers {
    public static final String WIDEST_PERCENTAGE = "100";

    private static final Pattern NUMBER = Pattern.compile("[-+]?\\d+(?:[.,]\\d+)?");

    // assets/brainagehud/font/spacing.json: U+2000 is 1 pixel wide, U+2001 2, U+2002 4 and so on up
    // to U+2006, which is 64.
    private static final Style SPACING =
            Style.EMPTY.withFont(
                    new FontDescription.Resource(
                            Identifier.fromNamespaceAndPath(BrainageHUD.MOD_ID, "spacing")));
    private static final char NARROWEST_SPACE = '\u2000';
    private static final int SPACES = 7;
    private static final int MAX_SPACING = (1 << SPACES) - 1;

    private FixedNumbers() {}

    /**
     * A line that ends in its only number. In an element on the left of the screen the number stays
     * next to its label and the spare width follows it.
     */
    public static MutableComponent endingInNumber(
            final CoreSettings settings, final String text, final String widest) {
        final MutableComponent line = line(text, widest);
        return switch (settings.elementAnchor) {
            case TOP_LEFT, LEFT, BOTTOM_LEFT -> {
                final Font font = Minecraft.getInstance().font;
                final int spare = font.width(line) - font.width(text);
                yield spare > 0 ? Component.literal(text).append(spacing(spare)) : line;
            }
            default -> line;
        };
    }

    /**
     * A line whose numbers are right-aligned in their columns.
     *
     * @param widest the widest value of each number in {@code text}, in order. The last one also
     *     goes for every number after it
     */
    public static MutableComponent line(final String text, final String... widest) {
        final Font font = Minecraft.getInstance().font;
        final MutableComponent line = Component.empty();
        final Matcher numbers = NUMBER.matcher(text);
        int written = 0;
        for (int i = 0; numbers.find(); i++) {
            final int spare =
                    font.width(widest[Math.min(i, widest.length - 1)])
                            - font.width(numbers.group());
            if (spare > 0) {
                line.append(text.substring(written, numbers.start())).append(spacing(spare));
                written = numbers.start();
            }
        }
        return line.append(text.substring(written));
    }

    private static Component spacing(final int width) {
        final int spacing = Math.min(width, MAX_SPACING);
        final StringBuilder spaces = new StringBuilder(SPACES);
        for (int i = 0; i < SPACES; i++) {
            if ((spacing >> i & 1) != 0) {
                spaces.append((char) (NARROWEST_SPACE + i));
            }
        }
        return Component.literal(spaces.toString()).withStyle(SPACING);
    }
}
