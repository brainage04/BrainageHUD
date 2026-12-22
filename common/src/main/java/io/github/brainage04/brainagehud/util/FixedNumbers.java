package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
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

    private static final String MISSING = "-";
    private static final Pattern NUMBER =
            Pattern.compile("[-+\u2212]?\\p{Nd}+(?:[.,\u066B]\\p{Nd}+)?");

    // assets/brainagehud/font/spacing.json: U+2000 is 1 pixel wide, U+2001 2, U+2002 4 and so on up
    // to U+2006, which is 64.
    private static final Style SPACING =
            Style.EMPTY.withFont(
                    new FontDescription.Resource(
                            Identifier.fromNamespaceAndPath(BrainageHUD.MOD_ID, "spacing")));
    private static final char NARROWEST_SPACE = '\u2000';
    private static final int SPACES = 7;
    private static final int MAX_SPACING = (1 << SPACES) - 1;

    /** The width of the widest value of each column that outgrew its {@code widest}. */
    private static final Object2IntMap<String> OUTGROWN = new Object2IntOpenHashMap<>();

    private FixedNumbers() {}

    /**
     * A line that ends in a value. In an element on the left of the screen the value stays next to
     * its label and the spare width follows it.
     */
    public static MutableComponent endingIn(
            final CoreSettings settings,
            final MutableComponent label,
            final String value,
            final String widest) {
        final Component spacing = spacing(spareWidth(value, widest));
        return switch (settings.elementAnchor) {
            case TOP_LEFT, LEFT, BOTTOM_LEFT -> label.append(value).append(spacing);
            default -> label.append(spacing).append(value);
        };
    }

    /** The label with a dash in the column of a value that is not known yet. */
    public static MutableComponent missing(final String label, final String widest) {
        return Component.literal(label)
                .append(spacing(spareWidth(MISSING, widest)))
                .append(MISSING);
    }

    /**
     * A line whose numbers are right-aligned in their columns.
     *
     * @param widest the widest value of each number in {@code text}, in order. The last one also
     *     goes for every number after it
     */
    public static MutableComponent line(final String text, final String... widest) {
        final MutableComponent line = Component.empty();
        final Matcher numbers = NUMBER.matcher(text);
        int written = 0;
        for (int i = 0; numbers.find(); i++) {
            final int spare = spareWidth(numbers.group(), widest[Math.min(i, widest.length - 1)]);
            if (spare > 0) {
                line.append(text.substring(written, numbers.start())).append(spacing(spare));
                written = numbers.start();
            }
        }
        return line.append(text.substring(written));
    }

    /**
     * The width of a value's column: that of {@code widest}, or of the widest value so far when one
     * was wider, so that a column never shrinks again.
     */
    public static int columnWidth(final String value, final String widest) {
        final Font font = Minecraft.getInstance().font;
        final int width = font.width(value);
        final int reserved = Math.max(font.width(widest), OUTGROWN.getInt(widest));
        if (width > reserved) {
            OUTGROWN.put(widest, width);
            return width;
        }
        return reserved;
    }

    private static int spareWidth(final String value, final String widest) {
        return columnWidth(value, widest) - Minecraft.getInstance().font.width(value);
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
