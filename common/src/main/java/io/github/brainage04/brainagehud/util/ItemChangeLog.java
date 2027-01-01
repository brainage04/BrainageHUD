package io.github.brainage04.brainagehud.util;

import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Turns per-tick snapshots of an inventory into a feed of net item gains and losses, one row per
 * item type, newest first. A snapshot is the item type and count of every slot, written with {@link
 * #setSlot} before each {@link #commit}. A tick whose snapshot equals the previous one touches no
 * heap, so a still inventory costs one comparison of the slot arrays.
 *
 * <p>A row's count is the net change since the row appeared, so a gain followed by an equal loss
 * removes the row. Every change refreshes the row's expiry. A change of context (a new player or
 * world) clears the feed and takes the next snapshots as the new baseline for {@code settleTicks}
 * ticks, so the inventory the server sends after joining, respawning or changing dimension is never
 * reported as a gain.
 *
 * @param <K> the item type, compared by {@link Object#equals}
 */
public final class ItemChangeLog<K> {
    /** A net change of one item type that has not faded yet. */
    public static final class Row<K> {
        private final @NotNull K item;
        private final int delta;
        private final long expiresAtTick;
        private final int foilDelta;

        public Row(final @NotNull K item, final int delta, final long expiresAtTick) {
            this(item, delta, expiresAtTick, 0);
        }

        private Row(
                final @NotNull K item,
                final int delta,
                final long expiresAtTick,
                final int foilDelta) {
            this.item = item;
            this.delta = delta;
            this.expiresAtTick = expiresAtTick;
            this.foilDelta = foilDelta;
        }

        /** Show glint only for a gain/loss that includes a glinting stack in that direction. */
        public boolean hasFoil() {
            return this.delta > 0 ? this.foilDelta > 0 : this.foilDelta < 0;
        }

        public @NotNull K item() {
            return this.item;
        }

        /** The net count change, positive for a gain and negative for a loss, never 0. */
        public int delta() {
            return this.delta;
        }

        public long expiresAtTick() {
            return this.expiresAtTick;
        }
    }

    private int slotCount;
    private final int settleTicks;
    private final int maxRows;
    private @Nullable Object[] nextItems;
    private int[] nextCounts;
    private @Nullable Object[] previousItems;
    private int[] previousCounts;
    private boolean[] nextFoil;
    private boolean[] previousFoil;
    private final List<Row<K>> rows = new ArrayList<>();
    private final Object2IntLinkedOpenHashMap<K> before = new Object2IntLinkedOpenHashMap<>();
    private final Object2IntLinkedOpenHashMap<K> after = new Object2IntLinkedOpenHashMap<>();
    private @Nullable Object context;
    private long settledAtTick;

    public ItemChangeLog(final int slotCount, final int settleTicks, final int maxRows) {
        if (slotCount < 1 || settleTicks < 0 || maxRows < 1) {
            throw new IllegalArgumentException(
                    "Need at least one slot and row and a non-negative settle time, got %d slots, %d settle ticks and %d rows"
                            .formatted(slotCount, settleTicks, maxRows));
        }
        this.slotCount = slotCount;
        this.settleTicks = settleTicks;
        this.maxRows = maxRows;
        this.nextItems = new Object[slotCount];
        this.nextCounts = new int[slotCount];
        this.previousItems = new Object[slotCount];
        this.previousCounts = new int[slotCount];
        this.nextFoil = new boolean[slotCount];
        this.previousFoil = new boolean[slotCount];
    }

    /**
     * Makes room for at least {@code count} slots. Steady-state calls with the same count allocate
     * nothing. New slots start empty in both snapshots, so call this before the {@link #commit}
     * that should take them as baseline.
     */
    public void ensureSlots(final int count) {
        if (count <= this.slotCount) {
            return;
        }
        this.nextItems = Arrays.copyOf(this.nextItems, count);
        this.nextCounts = Arrays.copyOf(this.nextCounts, count);
        this.previousItems = Arrays.copyOf(this.previousItems, count);
        this.previousCounts = Arrays.copyOf(this.previousCounts, count);
        this.nextFoil = Arrays.copyOf(this.nextFoil, count);
        this.previousFoil = Arrays.copyOf(this.previousFoil, count);
        this.slotCount = count;
    }

    /** Sets what a slot holds in the snapshot the next {@link #commit} reads, null when empty. */
    public void setSlot(
            final int slot, final @Nullable K item, final int count, final boolean foil) {
        this.nextItems[slot] = item;
        this.nextCounts[slot] = item == null ? 0 : count;
        this.nextFoil[slot] = foil;
    }

    /**
     * Compares the snapshot with the previous one and records the difference, then drops the rows
     * that expired.
     *
     * @param newContext the player or world the snapshot belongs to, compared by identity
     * @param tick the current tick, which only ever increases
     * @param lifetimeTicks how many ticks the rows this snapshot changes stay
     */
    public void commit(final @NotNull Object newContext, final long tick, final int lifetimeTicks) {
        this.dropExpired(tick);

        if (newContext != this.context) {
            this.context = newContext;
            this.rows.clear();
            this.settledAtTick = tick + this.settleTicks;
            this.takeBaseline();
            return;
        }
        if (tick < this.settledAtTick) {
            this.takeBaseline();
            return;
        }
        if (Arrays.equals(this.nextItems, this.previousItems)
                && Arrays.equals(this.nextCounts, this.previousCounts)) {
            // Enchanting in place updates the next loss's icon, but isn't a pickup.
            if (!Arrays.equals(this.nextFoil, this.previousFoil)) {
                System.arraycopy(this.nextFoil, 0, this.previousFoil, 0, this.slotCount);
            }
            return;
        }

        this.total(this.previousItems, this.previousCounts, this.before);
        this.total(this.nextItems, this.nextCounts, this.after);

        for (Object2IntMap.Entry<K> entry : this.after.object2IntEntrySet()) {
            this.apply(
                    entry.getKey(),
                    entry.getIntValue() - this.before.getInt(entry.getKey()),
                    tick + lifetimeTicks);
        }
        for (Object2IntMap.Entry<K> entry : this.before.object2IntEntrySet()) {
            if (!this.after.containsKey(entry.getKey())) {
                this.apply(entry.getKey(), -entry.getIntValue(), tick + lifetimeTicks);
            }
        }

        this.takeBaseline();
    }

    /** Forgets the baseline and the feed, so the next {@link #commit} starts afresh. */
    public void reset() {
        this.context = null;
        this.rows.clear();
    }

    /** The number of rows, newest first. */
    public int size() {
        return this.rows.size();
    }

    public @NotNull Row<K> row(final int index) {
        return this.rows.get(index);
    }

    private void dropExpired(final long tick) {
        for (int i = this.rows.size() - 1; i >= 0; i--) {
            if (this.rows.get(i).expiresAtTick <= tick) {
                this.rows.remove(i);
            }
        }
    }

    private void takeBaseline() {
        System.arraycopy(this.nextItems, 0, this.previousItems, 0, this.slotCount);
        System.arraycopy(this.nextCounts, 0, this.previousCounts, 0, this.slotCount);
        System.arraycopy(this.nextFoil, 0, this.previousFoil, 0, this.slotCount);
    }

    @SuppressWarnings("unchecked")
    private void total(
            final @Nullable Object[] items,
            final int[] counts,
            final Object2IntLinkedOpenHashMap<K> totals) {
        totals.clear();
        for (int slot = 0; slot < this.slotCount; slot++) {
            if (items[slot] != null) {
                totals.addTo((K) items[slot], counts[slot]);
            }
        }
    }

    private void apply(final K item, final int change, final long expiresAtTick) {
        if (change == 0) {
            return;
        }

        int net = change;
        int foilDelta = 0;
        for (int slot = 0; slot < this.slotCount; slot++) {
            if (this.nextFoil[slot] && item.equals(this.nextItems[slot])) {
                foilDelta += this.nextCounts[slot];
            }
            if (this.previousFoil[slot] && item.equals(this.previousItems[slot])) {
                foilDelta -= this.previousCounts[slot];
            }
        }
        for (int i = 0; i < this.rows.size(); i++) {
            if (this.rows.get(i).item.equals(item)) {
                final Row<K> old = this.rows.remove(i);
                net += old.delta;
                foilDelta += old.foilDelta;
                break;
            }
        }
        if (net == 0) {
            return;
        }

        this.rows.addFirst(new Row<>(item, net, expiresAtTick, foilDelta));
        if (this.rows.size() > this.maxRows) {
            this.rows.removeLast();
        }
    }
}
