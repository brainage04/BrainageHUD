package io.github.brainage04.brainagehud.screen;

import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointActions;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public class WaypointEditScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFA0A0A0;
    private static final int RED = 0xFFFF5555;
    private static final int FIELD_WIDTH = 200;
    private static final int COORDINATE_WIDTH = 64;
    private static final int BUTTON_GAP = 4;
    private static final int FIELD_HEIGHT = Button.DEFAULT_HEIGHT;
    private static final int TITLE_Y = 20;
    private static final int NAME_Y = 60;
    private static final int COORDINATE_Y = 104;
    private static final int LABEL_OFFSET = 11;
    private static final int ERROR_Y = 140;
    private static final int BOTTOM_MARGIN = 28;

    private final Screen parent;
    @Nullable private final Waypoint waypoint;
    private EditBox nameBox;
    private EditBox xBox;
    private EditBox yBox;
    private EditBox zBox;
    @Nullable private String error;

    public WaypointEditScreen(final Screen parent, @Nullable final Waypoint waypoint) {
        super(Component.literal(waypoint == null ? "Create Waypoint" : "Edit Waypoint"));
        this.parent = parent;
        this.waypoint = waypoint;
    }

    @Override
    protected void init() {
        final String name = this.nameBox == null ? null : this.nameBox.getValue();
        final String x = this.xBox == null ? null : this.xBox.getValue();
        final String y = this.yBox == null ? null : this.yBox.getValue();
        final String z = this.zBox == null ? null : this.zBox.getValue();
        final int left = (this.width - FIELD_WIDTH) / 2;

        this.nameBox =
                this.addRenderableWidget(
                        new EditBox(
                                this.font,
                                left,
                                NAME_Y,
                                FIELD_WIDTH,
                                FIELD_HEIGHT,
                                Component.literal("Name")));
        this.nameBox.setMaxLength(WaypointActions.MAX_NAME_LENGTH);
        this.xBox =
                this.addRenderableWidget(
                        new EditBox(
                                this.font,
                                left,
                                COORDINATE_Y,
                                COORDINATE_WIDTH,
                                FIELD_HEIGHT,
                                Component.literal("X")));
        this.yBox =
                this.addRenderableWidget(
                        new EditBox(
                                this.font,
                                left + (FIELD_WIDTH - COORDINATE_WIDTH) / 2,
                                COORDINATE_Y,
                                COORDINATE_WIDTH,
                                FIELD_HEIGHT,
                                Component.literal("Y")));
        this.zBox =
                this.addRenderableWidget(
                        new EditBox(
                                this.font,
                                left + FIELD_WIDTH - COORDINATE_WIDTH,
                                COORDINATE_Y,
                                COORDINATE_WIDTH,
                                FIELD_HEIGHT,
                                Component.literal("Z")));

        if (name == null) {
            this.fillInitialValues();
        } else {
            this.nameBox.setValue(name);
            this.xBox.setValue(x);
            this.yBox.setValue(y);
            this.zBox.setValue(z);
        }

        final int buttonWidth = (FIELD_WIDTH - BUTTON_GAP) / 2;
        this.addRenderableWidget(
                Button.builder(Component.literal("Save"), button -> this.save())
                        .bounds(
                                left,
                                this.height - BOTTOM_MARGIN,
                                buttonWidth,
                                Button.DEFAULT_HEIGHT)
                        .build());
        this.addRenderableWidget(
                Button.builder(Component.literal("Cancel"), button -> this.onClose())
                        .bounds(
                                left + buttonWidth + BUTTON_GAP,
                                this.height - BOTTOM_MARGIN,
                                buttonWidth,
                                Button.DEFAULT_HEIGHT)
                        .build());

        this.setInitialFocus(this.nameBox);
    }

    private void fillInitialValues() {
        if (this.waypoint != null) {
            this.nameBox.setValue(this.waypoint.name);
            this.setPosition(this.waypoint.pos());
            return;
        }

        this.nameBox.setValue(
                WaypointStore.nextQuickName(WaypointStore.current().orElse(List.of())));
        if (minecraft.player != null) {
            this.setPosition(minecraft.player.blockPosition());
        }
    }

    private void setPosition(final BlockPos pos) {
        this.xBox.setValue(Integer.toString(pos.getX()));
        this.yBox.setValue(Integer.toString(pos.getY()));
        this.zBox.setValue(Integer.toString(pos.getZ()));
    }

    @Override
    public void extractRenderState(
            final GuiGraphicsExtractor graphics,
            final int mouseX,
            final int mouseY,
            final float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, TITLE_Y, WHITE);
        graphics.text(
                this.font, "Name", this.nameBox.getX(), this.nameBox.getY() - LABEL_OFFSET, GREY);
        graphics.text(this.font, "X", this.xBox.getX(), this.xBox.getY() - LABEL_OFFSET, GREY);
        graphics.text(this.font, "Y", this.yBox.getX(), this.yBox.getY() - LABEL_OFFSET, GREY);
        graphics.text(this.font, "Z", this.zBox.getX(), this.zBox.getY() - LABEL_OFFSET, GREY);
        if (this.error != null) {
            graphics.centeredText(this.font, this.error, this.width / 2, ERROR_Y, RED);
        }
    }

    private void save() {
        final String name = this.nameBox.getValue().strip();
        final Optional<BlockPos> pos = this.parsePosition();
        final Optional<String> problem = WaypointActions.validateName(name);
        if (problem.isPresent()) {
            this.error = problem.get();
            return;
        }
        if (pos.isEmpty()) {
            this.error = "X, Y and Z must be whole numbers.";
            return;
        }

        if (this.waypoint == null) {
            if (WaypointActions.create(name, pos.get()).isEmpty()) {
                this.error = "Could not create the waypoint; see chat.";
                return;
            }
        } else {
            final List<Waypoint> waypoints = WaypointStore.current().orElse(List.of());
            final Optional<Waypoint> sameName = WaypointStore.find(waypoints, name);
            if (sameName.isPresent() && sameName.get() != this.waypoint) {
                this.error = "Another waypoint is already called \"%s\".".formatted(name);
                return;
            }

            this.waypoint.name = name;
            this.waypoint.x = pos.get().getX();
            this.waypoint.y = pos.get().getY();
            this.waypoint.z = pos.get().getZ();
            WaypointStore.save();
        }

        this.onClose();
    }

    private Optional<BlockPos> parsePosition() {
        try {
            return Optional.of(
                    new BlockPos(
                            Integer.parseInt(this.xBox.getValue().strip()),
                            Integer.parseInt(this.yBox.getValue().strip()),
                            Integer.parseInt(this.zBox.getValue().strip())));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(this.parent);
    }
}
