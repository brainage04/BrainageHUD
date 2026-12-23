package io.github.brainage04.brainagehud.util;

import io.github.brainage04.hudrendererlib.util.NumberLines;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class InventoryCounter {
    private static final String WIDEST_COUNT = "999";

    private InventoryCounter() {}

    public record Count(int total, List<Integer> perSlot) {
        static final Count NONE = new Count(0, List.of());

        Count plus(final int amount) {
            final List<Integer> slots = new ArrayList<>(this.perSlot);
            slots.add(amount);
            return new Count(this.total + amount, slots);
        }
    }

    public static List<ItemStack> slots(final LocalPlayer player) {
        final Inventory inventory = player.getInventory();
        final List<ItemStack> slots = new ArrayList<>(Inventory.SLOT_OFFHAND + 1);
        for (int slot = 0; slot <= Inventory.SLOT_OFFHAND; slot++) {
            slots.add(inventory.getItem(slot));
        }
        return slots;
    }

    public static Count count(final List<ItemStack> slots, final Predicate<ItemStack> matches) {
        Count count = Count.NONE;
        for (ItemStack stack : slots) {
            if (!stack.isEmpty() && matches.test(stack)) {
                count = count.plus(stack.getCount());
            }
        }
        return count;
    }

    public static <K> Map<K, Count> countBy(
            final List<ItemStack> slots,
            final Predicate<ItemStack> matches,
            final Function<ItemStack, K> key) {
        final Map<K, Count> counts = new LinkedHashMap<>();
        for (ItemStack stack : slots) {
            if (!stack.isEmpty() && matches.test(stack)) {
                counts.merge(
                        key.apply(stack),
                        Count.NONE.plus(stack.getCount()),
                        (existing, added) -> existing.plus(added.total()));
            }
        }
        return counts;
    }

    public static Component header(final String title, final boolean none) {
        final MutableComponent header =
                Component.empty().append(Component.literal(title).withStyle(ChatFormatting.BOLD));
        if (none) {
            header.append(Component.literal(" N/A").withStyle(ChatFormatting.RED));
        }
        return header;
    }

    public static void addLine(
            final NumberLines lines,
            final String label,
            final Count count,
            final boolean showSlots) {
        final int total = count.total();
        addLine(lines, label, total)
                .text(format(count, showSlots).substring(Integer.toString(total).length()));
    }

    /** A count with room for a few hundred, so that a list keeps its width when one changes. */
    public static NumberLines.Line addLine(
            final NumberLines lines, final String label, final int total) {
        return lines.line("counts")
                .label(label + ": ")
                .value(Integer.toString(total), WIDEST_COUNT);
    }

    /** The width of a line that its name leaves for the rest. */
    public static int roomForCount(final Font font) {
        return font.width(":")
                + font.width(" ") * NumberLines.EDGE_GAP_SPACES
                + font.width(WIDEST_COUNT);
    }

    static String format(final Count count, final boolean showSlots) {
        return showSlots && count.perSlot().size() > 1
                ? count.total() + " " + count.perSlot()
                : Integer.toString(count.total());
    }
}
