package io.github.brainage04.brainagehud.recording;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import java.util.List;
import java.util.function.Function;
import me.shedaniel.clothconfig2.api.AbstractConfigEntry;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.BooleanListEntry;
import me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.world.phys.Vec2;

/** Finds the buttons and config rows of the film's screens, and clicks them. */
@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
final class ScreenMouse {
    private static final int OPEN_TICKS = 2;
    private static final int SCREEN_TIMEOUT_TICKS = 60;
    private static final int MAX_WHEEL_TURNS = 40;
    private static final double WHEEL_NOTCHES = 3.0D;

    /** The height of a Cloth Config category header, which its rows start below. */
    private static final int HEADER_HEIGHT = 24;

    private static final int HEADER_CENTRE = 10;

    /** Where the buttons stand, as a share of the list's width. A header takes a click anywhere. */
    private static final float BUTTON_COLUMN = 0.86F;

    private final ClientGameTestContext context;

    ScreenMouse(final ClientGameTestContext context) {
        this.context = context;
    }

    void click(final Vec2 at) {
        ClientGameTestMouse.click(this.context, at, InputConstants.MOUSE_BUTTON_LEFT);
    }

    void drag(final Vec2 from, final Vec2 to) {
        ClientGameTestMouse.glideTo(this.context, from);
        ClientGameTestMouse.drag(this.context, List.of(from, to), InputConstants.MOUSE_BUTTON_LEFT);
    }

    void pointAtButton(final String label) {
        ClientGameTestMouse.glideTo(
                this.context,
                this.context.computeOnClient(client -> centre(button(client, label))));
    }

    /** Clicks the open screen's button with this label. */
    void clickButton(final String label) {
        this.click(this.context.computeOnClient(client -> centre(button(client, label))));
    }

    /** Opens the mod's config editor with its key. */
    void openConfig(final KeyMapping key) {
        this.context.getInput().pressKey(key);
        this.context.waitFor(
                client -> client.gui.screen() instanceof ClothConfigScreen, SCREEN_TIMEOUT_TICKS);
        this.context.waitTicks(OPEN_TICKS);
    }

    void saveConfig() {
        this.clickButton("Save & Quit");
        this.context.waitFor(client -> client.gui.screen() == null, SCREEN_TIMEOUT_TICKS);
    }

    /**
     * Opens the categories on the way to a yes or no setting of the open config editor and clicks
     * it.
     */
    void toggle(final String setting, final String... categories) {
        SubCategoryListEntry category = null;
        for (final String name : categories) {
            final SubCategoryListEntry parent = category;
            category =
                    this.context.computeOnClient(
                            client -> find(rows(client, parent), SubCategoryListEntry.class, name));
            if (!category.isExpanded()) {
                this.clickRow(category, ScreenMouse::headerCentre);
            }
        }
        final SubCategoryListEntry parent = category;
        final BooleanListEntry entry =
                this.context.computeOnClient(
                        client -> find(rows(client, parent), BooleanListEntry.class, setting));
        final Boolean before = entry.getValue();
        this.clickRow(entry, ignored -> centre(buttonIn(entry)));
        if (before.equals(entry.getValue())) {
            throw new AssertionError("The click did not switch " + setting + " under " + parent);
        }
    }

    /** Closes a category, so that the next one is within reach. */
    void collapse(final String name) {
        final SubCategoryListEntry category =
                this.context.computeOnClient(
                        client -> find(rows(client, null), SubCategoryListEntry.class, name));
        this.clickRow(category, ScreenMouse::headerCentre);
    }

    private void clickRow(
            final AbstractConfigEntry<?> entry, final Function<AbstractConfigEntry<?>, Vec2> at) {
        this.scrollTo(entry);
        this.click(this.context.computeOnClient(client -> at.apply(entry)));
    }

    private void scrollTo(final AbstractConfigEntry<?> entry) {
        for (int turn = 0; turn < MAX_WHEEL_TURNS; turn++) {
            final int direction =
                    this.context.computeOnClient(
                            client -> {
                                final ClothConfigScreen screen = config(client);
                                final int top = rowTop(screen, entry);
                                if (top < screen.listWidget.top) {
                                    return 1;
                                }
                                return top + 2 * HEADER_CENTRE > screen.listWidget.bottom ? -1 : 0;
                            });
            if (direction == 0) {
                return;
            }
            this.context.getInput().scroll(direction * WHEEL_NOTCHES);
            this.waitForScroll();
        }
        throw new AssertionError("Could not scroll to " + entry.getFieldName().getString());
    }

    /** The list glides to its new place after a turn of the wheel. */
    private void waitForScroll() {
        double before = Double.NaN;
        double now = this.context.computeOnClient(client -> config(client).listWidget.getScroll());
        while (Math.abs(now - before) > 0.5D || Double.isNaN(before)) {
            this.context.waitTick();
            before = now;
            now = this.context.computeOnClient(client -> config(client).listWidget.getScroll());
        }
    }

    private static Vec2 headerCentre(final AbstractConfigEntry<?> entry) {
        final ClothConfigScreen screen = config(Minecraft.getInstance());
        return new Vec2(
                screen.listWidget.left + screen.listWidget.width * BUTTON_COLUMN,
                rowTop(screen, entry) + HEADER_CENTRE);
    }

    private static Vec2 centre(final Button button) {
        return new Vec2(
                button.getX() + button.getWidth() / 2.0F,
                button.getY() + button.getHeight() / 2.0F);
    }

    private static Button button(final Minecraft client, final String label) {
        return client.gui.screen().children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(label))
                .findFirst()
                .orElseThrow(
                        () -> new AssertionError(client.gui.screen() + " has no button " + label));
    }

    private static Button buttonIn(final ContainerEventHandler row) {
        return row.children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError(row + " has no button"));
    }

    private static ClothConfigScreen config(final Minecraft client) {
        if (client.gui.screen() instanceof final ClothConfigScreen screen) {
            return screen;
        }
        throw new AssertionError("Expected the config editor, not " + client.gui.screen());
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // Cloth Config returns the rows as raw entries
    private static List<? extends AbstractConfigEntry<?>> rows(
            final Minecraft client, final SubCategoryListEntry parent) {
        return parent == null
                ? (List<? extends AbstractConfigEntry<?>>)
                        (List) config(client).listWidget.children()
                : (List<? extends AbstractConfigEntry<?>>) (List) parent.filteredEntries();
    }

    private static <T extends AbstractConfigEntry<?>> T find(
            final List<? extends AbstractConfigEntry<?>> rows,
            final Class<T> type,
            final String name) {
        for (final AbstractConfigEntry<?> row : rows) {
            if (type.isInstance(row) && row.getFieldName().getString().equals(name)) {
                return type.cast(row);
            }
        }
        throw new AssertionError("The config editor has no row " + name);
    }

    private static int rowTop(final ClothConfigScreen screen, final AbstractConfigEntry<?> wanted) {
        final List<? extends AbstractConfigEntry<?>> rows = rows(Minecraft.getInstance(), null);
        for (int index = 0; index < rows.size(); index++) {
            final int top = rowTop(rows.get(index), screen.listWidget.getRowTop(index), wanted);
            if (top != Integer.MIN_VALUE) {
                return top;
            }
        }
        throw new AssertionError(wanted.getFieldName().getString() + " is not on the screen");
    }

    private static int rowTop(
            final AbstractConfigEntry<?> row, final int top, final AbstractConfigEntry<?> wanted) {
        if (row == wanted) {
            return top;
        }
        if (row instanceof final SubCategoryListEntry category && category.isExpanded()) {
            int childTop = top + HEADER_HEIGHT;
            for (final AbstractConfigEntry<?> child : rows(Minecraft.getInstance(), category)) {
                final int found = rowTop(child, childTop, wanted);
                if (found != Integer.MIN_VALUE) {
                    return found;
                }
                childTop += child.getItemHeight();
            }
        }
        return Integer.MIN_VALUE;
    }
}
