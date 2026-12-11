package io.github.brainage04.brainagehud.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemChangeLogTest {
    private static final int SLOTS = 4;
    private static final int SETTLE_TICKS = 3;
    private static final int MAX_ROWS = 3;
    private static final int LIFETIME = 100;
    private static final Object WORLD = new Object();

    private final ItemChangeLog<String> log = new ItemChangeLog<>(SLOTS, SETTLE_TICKS, MAX_ROWS);
    private long tick;

    /** Commits one tick whose snapshot is the given item and count of each slot. */
    private void tick(final Object context, final Object... slots) {
        for (int slot = 0; slot < SLOTS; slot++) {
            final int index = slot * 2;
            if (index >= slots.length) {
                this.log.setSlot(slot, null, 0);
            } else {
                this.log.setSlot(slot, (String) slots[index], (Integer) slots[index + 1]);
            }
        }
        this.log.commit(context, this.tick++, LIFETIME);
    }

    private void settle(final Object... slots) {
        for (int i = 0; i <= SETTLE_TICKS; i++) {
            this.tick(WORLD, slots);
        }
    }

    private List<String> rows() {
        final List<String> rows = new ArrayList<>();
        for (int i = 0; i < this.log.size(); i++) {
            rows.add("%+d %s".formatted(this.log.row(i).delta(), this.log.row(i).item()));
        }
        return rows;
    }

    @Test
    void startingInventoryIsNotLoggedAsGains() {
        this.tick(WORLD, "iron", 64, "bread", 3);
        this.tick(WORLD, "iron", 64, "bread", 3);
        // the server's inventory packet lands a few ticks after joining
        this.tick(WORLD, "iron", 64, "bread", 3, "sword", 1);
        this.tick(WORLD, "iron", 64, "bread", 3, "sword", 1);
        this.tick(WORLD, "iron", 64, "bread", 3, "sword", 1);

        assertEquals(List.of(), this.rows());
    }

    @Test
    void newContextClearsTheFeedAndRebaselines() {
        this.settle("iron", 1);
        this.tick(WORLD, "iron", 5);
        assertEquals(List.of("+4 iron"), this.rows());

        final Object respawned = new Object();
        this.tick(respawned, "bread", 9);
        this.tick(respawned, "bread", 9, "sword", 1);

        assertEquals(List.of(), this.rows());
    }

    @Test
    void gainsAndLossesAreSignedPerItemType() {
        this.settle("iron", 10, "bread", 3);
        this.tick(WORLD, "iron", 12, "bread", 1);

        assertEquals(List.of("-2 bread", "+2 iron"), this.rows());
    }

    @Test
    void itemMovingBetweenSlotsIsNotAChange() {
        this.settle("iron", 10, null, 0, null, 0, "bread", 3);
        this.tick(WORLD, null, 0, "bread", 3, "iron", 10);

        assertEquals(List.of(), this.rows());
    }

    @Test
    void splitStacksAreSummedPerItemType() {
        this.settle("iron", 10);
        this.tick(WORLD, "iron", 10, "iron", 6);

        assertEquals(List.of("+6 iron"), this.rows());
    }

    @Test
    void rapidChangesOfOneItemCoalesceAndRefreshTheExpiry() {
        this.settle("iron", 1);
        this.tick(WORLD, "iron", 2);
        final long firstExpiry = this.log.row(0).expiresAtTick();
        this.tick(WORLD, "iron", 5);

        assertEquals(List.of("+4 iron"), this.rows());
        assertEquals(firstExpiry + 1, this.log.row(0).expiresAtTick());
    }

    @Test
    void gainThenEqualLossRemovesTheRow() {
        this.settle("iron", 1);
        this.tick(WORLD, "iron", 9);
        this.tick(WORLD, "iron", 1);

        assertEquals(List.of(), this.rows());
    }

    @Test
    void lossThenSmallerGainLeavesTheNetLoss() {
        this.settle("iron", 10);
        this.tick(WORLD, "iron", 4);
        this.tick(WORLD, "iron", 6);

        assertEquals(List.of("-4 iron"), this.rows());
    }

    @Test
    void newestChangeIsListedFirstAndOldestIsDroppedBeyondTheCap() {
        this.settle();
        this.tick(WORLD, "a", 1);
        this.tick(WORLD, "a", 1, "b", 1);
        this.tick(WORLD, "a", 1, "b", 1, "c", 1);
        this.tick(WORLD, "a", 1, "b", 1, "c", 1, "d", 1);

        assertEquals(List.of("+1 d", "+1 c", "+1 b"), this.rows());
    }

    @Test
    void updatedRowMovesToTheTop() {
        this.settle("a", 1, "b", 1);
        this.tick(WORLD, "a", 2, "b", 1);
        this.tick(WORLD, "a", 2, "b", 2);
        this.tick(WORLD, "a", 3, "b", 2);

        assertEquals(List.of("+2 a", "+1 b"), this.rows());
    }

    @Test
    void rowsExpireOnceTheirLifetimeIsOver() {
        this.settle("iron", 1);
        this.tick(WORLD, "iron", 2);
        final long expiry = this.log.row(0).expiresAtTick();

        while (this.tick < expiry) {
            this.tick(WORLD, "iron", 2);
        }
        assertEquals(List.of("+1 iron"), this.rows());

        this.tick(WORLD, "iron", 2);
        assertEquals(List.of(), this.rows());
    }

    @Test
    void resetForgetsTheBaselineSoTheNextSnapshotIsNotAGain() {
        this.settle("iron", 1);
        this.log.reset();
        this.tick(WORLD, "iron", 50);
        this.tick(WORLD, "iron", 50);

        assertEquals(List.of(), this.rows());
    }

    @Test
    void itemMovingIntoASlotAddedLaterIsNotAChange() {
        this.settle("iron", 10);
        this.log.ensureSlots(SLOTS + 2);
        this.log.setSlot(0, null, 0);
        this.log.setSlot(SLOTS + 1, "iron", 10);
        this.log.commit(WORLD, this.tick++, LIFETIME);

        assertEquals(List.of(), this.rows());
    }

    @Test
    void invalidSizesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ItemChangeLog<String>(0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new ItemChangeLog<String>(1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ItemChangeLog<String>(1, 0, 0));
    }
}
