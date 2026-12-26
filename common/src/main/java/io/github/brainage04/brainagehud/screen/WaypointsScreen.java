package io.github.brainage04.brainagehud.screen;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointActions;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.brainagehud.waypoint.WorldCentre;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

public class WaypointsScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFA0A0A0;
    private static final int BUTTON_WIDTH = 74;
    private static final int BUTTON_GAP = 4;
    private static final int BUTTON_COUNT = 4;
    private static final int TOGGLE_COLUMN = 2;
    private static final int DELETE_COLUMN = 3;
    private static final int BUTTON_ROW_BOTTOM_OFFSET = 56;
    private static final int DONE_WIDTH = 200;
    private static final int BOTTOM_MARGIN = 28;
    private static final int TITLE_Y = 12;
    private static final int MESSAGE_OFFSET = 20;
    private static final int LIST_TOP = 32;
    private static final int LIST_FOOTER_HEIGHT = 64;
    private static final int LIST_ITEM_HEIGHT = 24;
    private static final int LIST_ROW_WIDTH = 300;
    private static final String HIDDEN_LABEL = "(hidden)";
    private static final int HIDDEN_LABEL_GAP = 6;
    private static final int TEXT_INSET = 2;
    private static final int DETAIL_LINE_OFFSET = 11;

    @Nullable private final Screen parent;
    @Nullable private List<Waypoint> waypoints;
    private WaypointList list;
    private Button editButton;
    private Button toggleButton;
    private Button deleteButton;

    public WaypointsScreen(@Nullable final Screen parent) {
        super(Component.literal("Waypoints"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.waypoints = WaypointStore.current().orElse(null);

        this.list =
                this.addRenderableWidget(
                        new WaypointList(
                                this.minecraft,
                                this.width,
                                this.height - LIST_TOP - LIST_FOOTER_HEIGHT,
                                LIST_TOP,
                                LIST_ITEM_HEIGHT));
        if (this.waypoints != null && minecraft.level != null) {
            this.list.add(
                    new WaypointEntry(
                            WorldCentre.in(minecraft.level.dimension().identifier().toString()),
                            true));
            this.waypoints.forEach(waypoint -> this.list.add(new WaypointEntry(waypoint, false)));
        }

        final int rowWidth = BUTTON_WIDTH * BUTTON_COUNT + BUTTON_GAP * (BUTTON_COUNT - 1);
        final int left = (this.width - rowWidth) / 2;
        final int rowY = this.height - BUTTON_ROW_BOTTOM_OFFSET;
        final Button addButton =
                this.addRenderableWidget(
                        Button.builder(Component.literal("Add"), button -> this.edit(null))
                                .bounds(left, rowY, BUTTON_WIDTH, Button.DEFAULT_HEIGHT)
                                .build());
        addButton.active = this.waypoints != null;
        this.editButton =
                this.addRenderableWidget(
                        Button.builder(
                                        Component.literal("Edit"),
                                        button -> this.selectedOwn().ifPresent(this::edit))
                                .bounds(
                                        left + (BUTTON_WIDTH + BUTTON_GAP),
                                        rowY,
                                        BUTTON_WIDTH,
                                        Button.DEFAULT_HEIGHT)
                                .build());
        this.toggleButton =
                this.addRenderableWidget(
                        Button.builder(Component.literal("Hide"), button -> this.toggleSelected())
                                .bounds(
                                        left + (BUTTON_WIDTH + BUTTON_GAP) * TOGGLE_COLUMN,
                                        rowY,
                                        BUTTON_WIDTH,
                                        Button.DEFAULT_HEIGHT)
                                .build());
        this.deleteButton =
                this.addRenderableWidget(
                        Button.builder(Component.literal("Delete"), button -> this.deleteSelected())
                                .bounds(
                                        left + (BUTTON_WIDTH + BUTTON_GAP) * DELETE_COLUMN,
                                        rowY,
                                        BUTTON_WIDTH,
                                        Button.DEFAULT_HEIGHT)
                                .build());
        this.addRenderableWidget(
                Button.builder(Component.literal("Done"), button -> this.onClose())
                        .bounds(
                                (this.width - DONE_WIDTH) / 2,
                                this.height - BOTTOM_MARGIN,
                                DONE_WIDTH,
                                Button.DEFAULT_HEIGHT)
                        .build());

        this.updateButtons();
    }

    @Override
    public void extractRenderState(
            final GuiGraphicsExtractor graphics,
            final int mouseX,
            final int mouseY,
            final float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, TITLE_Y, WHITE);

        if (this.waypoints == null) {
            graphics.centeredText(
                    this.font,
                    "Waypoints are kept per world. Join a world to manage them.",
                    this.width / 2,
                    this.height / 2 - MESSAGE_OFFSET,
                    GREY);
        } else if (this.waypoints.isEmpty()) {
            graphics.centeredText(
                    this.font,
                    "No waypoints of your own yet. Press Add, or the Create Waypoint key in game.",
                    this.width / 2,
                    this.height / 2 - MESSAGE_OFFSET,
                    GREY);
        }
    }

    @Override
    public boolean keyPressed(final KeyEvent event) {
        if (event.key() == InputConstants.KEY_DELETE && this.deleteSelected()) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(this.parent);
    }

    private Optional<Waypoint> selected() {
        final WaypointEntry entry = this.list.getSelected();
        return entry == null ? Optional.empty() : Optional.of(entry.waypoint);
    }

    private Optional<Waypoint> selectedOwn() {
        final WaypointEntry entry = this.list.getSelected();
        return entry == null || entry.builtIn ? Optional.empty() : Optional.of(entry.waypoint);
    }

    private void edit(@Nullable final Waypoint waypoint) {
        minecraft.gui.setScreen(new WaypointEditScreen(this, waypoint));
    }

    private void toggleSelected() {
        final WaypointEntry entry = this.list.getSelected();
        if (entry == null) {
            return;
        }

        entry.waypoint.visible = !entry.waypoint.visible;
        if (entry.builtIn) {
            WorldCentre.setVisible(entry.waypoint.visible);
        } else {
            WaypointStore.save();
        }
        entry.fitLabels();
        this.updateButtons();
    }

    private boolean deleteSelected() {
        final WaypointEntry entry = this.list.getSelected();
        if (entry == null || entry.builtIn) {
            return false;
        }

        WaypointActions.remove(entry.waypoint.name);
        this.list.remove(entry);
        this.updateButtons();
        return true;
    }

    private void updateButtons() {
        final Optional<Waypoint> selected = this.selected();
        this.editButton.active = this.selectedOwn().isPresent();
        this.toggleButton.active = selected.isPresent();
        this.deleteButton.active = this.selectedOwn().isPresent();
        this.toggleButton.setMessage(
                Component.literal(
                        selected.map(waypoint -> waypoint.visible).orElse(true) ? "Hide" : "Show"));
    }

    private final class WaypointList extends ObjectSelectionList<WaypointEntry> {
        private WaypointList(
                final Minecraft minecraft,
                final int width,
                final int height,
                final int y,
                final int itemHeight) {
            super(minecraft, width, height, y, itemHeight);
        }

        private void add(final WaypointEntry entry) {
            this.addEntry(entry);
        }

        private void remove(final WaypointEntry entry) {
            this.removeEntry(entry);
            this.setSelected(null);
        }

        @Override
        public void setSelected(@Nullable final WaypointEntry entry) {
            super.setSelected(entry);
            if (WaypointsScreen.this.editButton != null) {
                WaypointsScreen.this.updateButtons();
            }
        }

        @Override
        public int getRowWidth() {
            return LIST_ROW_WIDTH;
        }
    }

    private final class WaypointEntry extends ObjectSelectionList.Entry<WaypointEntry> {
        private final Waypoint waypoint;
        private final boolean builtIn;
        private FormattedCharSequence name;
        private FormattedCharSequence detail;
        @Nullable private List<FormattedCharSequence> tooltip;

        private WaypointEntry(final Waypoint waypoint, final boolean builtIn) {
            this.waypoint = waypoint;
            this.builtIn = builtIn;
        }

        @Override
        public void setWidth(final int width) {
            super.setWidth(width);
            this.fitLabels();
        }

        private void fitLabels() {
            final Font font = WaypointsScreen.this.font;
            final int available = this.getContentWidth() - 2 * TEXT_INSET;
            final int nameWidth =
                    this.waypoint.visible
                            ? available
                            : available - HIDDEN_LABEL_GAP - font.width(HIDDEN_LABEL);
            final Component fullName = WaypointActions.name(this.waypoint);
            final String where =
                    this.builtIn
                            ? "every dimension"
                            : WaypointActions.dimensionName(this.waypoint.dimension);
            final Component fullDetail =
                    Component.literal(this.waypoint.pos().toShortString() + "  " + where);
            final List<FormattedCharSequence> shortened = new ArrayList<>();
            this.name = fit(font, fullName, nameWidth);
            if (font.width(fullName) > nameWidth) {
                shortened.addAll(font.split(fullName, available));
            }
            this.detail = fit(font, fullDetail, available);
            if (font.width(fullDetail) > available
                    || !this.builtIn && WaypointActions.isShortened(this.waypoint.dimension)) {
                shortened.addAll(
                        font.split(
                                Component.literal(this.builtIn ? where : this.waypoint.dimension),
                                available));
            }
            this.tooltip = shortened.isEmpty() ? null : shortened;
        }

        private static FormattedCharSequence fit(
                final Font font, final Component text, final int width) {
            return font.width(text) > width
                    ? ComponentRenderUtils.clipText(text, font, width)
                    : text.getVisualOrderText();
        }

        @Override
        public void extractContent(
                final GuiGraphicsExtractor graphics,
                final int mouseX,
                final int mouseY,
                final boolean hovered,
                final float partialTick) {
            final int x = this.getContentX() + TEXT_INSET;
            final int y = this.getContentY() + 1;
            final Font font = WaypointsScreen.this.font;
            graphics.text(font, this.name, x, y, WHITE);
            if (!this.waypoint.visible) {
                graphics.text(
                        font, HIDDEN_LABEL, x + font.width(this.name) + HIDDEN_LABEL_GAP, y, GREY);
            }
            graphics.text(font, this.detail, x, y + DETAIL_LINE_OFFSET, GREY);
            if (hovered && this.tooltip != null) {
                graphics.setTooltipForNextFrame(this.tooltip, mouseX, mouseY);
            }
        }

        @Override
        public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
            if (doubleClick && !this.builtIn) {
                WaypointsScreen.this.edit(this.waypoint);
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public Component getNarration() {
            return Component.literal(this.waypoint.name);
        }
    }
}
