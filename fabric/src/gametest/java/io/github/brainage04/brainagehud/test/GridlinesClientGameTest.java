package io.github.brainage04.brainagehud.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.Window;
import io.github.brainage04.brainagehud.screen.WaypointEditScreen;
import io.github.brainage04.brainagehud.screen.WaypointsScreen;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;

/**
 * Checks the waypoint screens' rows: the four action buttons share one width, one row and one gap,
 * and the row is centred on the Done button; the edit screen's fields share one left edge and one
 * width, and its Save and Cancel pair spans the same edges with one width and one gap. Both screens
 * are checked at the default size, at the 320-unit floor, at a large size and at the film's size.
 * When {@value #DIRECTORY_ENV} names a directory, it also writes each screen's geometry and a
 * screenshot there, so a guide-line overlay can be drawn from the layout the game computed.
 */
@SuppressWarnings("UnstableApiUsage")
public final class GridlinesClientGameTest implements FabricClientGameTest {
    public static final String DIRECTORY_ENV = "BRAINAGEHUD_GRIDLINES_DIR";

    // Pins the screens' design value; the screens' own constant is private, and reading it would
    // make
    // the check tautological.
    private static final int BUTTON_GAP = 4;

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isFilm()) {
            return;
        }
        final String directory = System.getenv(DIRECTORY_ENV);
        final String name = directory == null ? "" : directory.strip();
        final Path output = name.isEmpty() ? null : Path.of(name);
        final Properties serverProperties = ClientGameTestServers.flatServerProperties();
        ClientGameTestServers.withDedicatedServer(
                context,
                serverProperties,
                "BrainageHUD gridlines GameTest",
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    context.waitTicks(20);
                    final int[] original =
                            context.computeOnClient(
                                    client ->
                                            new int[] {
                                                client.getWindow().getWidth(),
                                                client.getWindow().getHeight()
                                            });
                    final int originalScale =
                            context.computeOnClient(client -> client.options.guiScale().get());
                    openBothScreens(context, output, true);
                    for (int[] size :
                            new int[][] {
                                {Window.MIN_WINDOW_WIDTH, Window.MIN_WINDOW_HEIGHT},
                                {1280, 720},
                                {1920, 1080, 2}
                            }) {
                        if (size.length > 2) {
                            context.runOnClient(
                                    client -> {
                                        // film-setting: the size the film records at, checked
                                        // outside recordings
                                        client.options.guiScale().set(size[2]);
                                        client.resizeGui();
                                    });
                        }
                        context.getInput().resizeWindow(size[0], size[1]);
                        context.waitTicks(5);
                        // The narrow case only proves anything if the GUI really is at the
                        // floor.
                        if (size[0] == Window.MIN_WINDOW_WIDTH) {
                            final int guiWidth =
                                    context.computeOnClient(
                                            client ->
                                                    client.gui.screen() == null
                                                            ? client.getWindow().getGuiScaledWidth()
                                                            : client.gui.screen().width);
                            if (guiWidth != Window.MIN_WINDOW_WIDTH) {
                                throw new AssertionError(
                                        "The "
                                                + size[0]
                                                + "x"
                                                + size[1]
                                                + " window gives a "
                                                + guiWidth
                                                + "-unit GUI, so the narrow case is not narrow");
                            }
                        }
                        openBothScreens(context, output, false);
                    }
                    context.getInput().resizeWindow(original[0], original[1]);
                    context.runOnClient(
                            client -> {
                                // film-setting: restores the scale after the resize check
                                client.options.guiScale().set(originalScale);
                                client.resizeGui();
                            });
                    context.waitTicks(5);
                });
    }

    private static void openBothScreens(
            final ClientGameTestContext context, final Path output, final boolean capture) {
        final int[] size =
                context.computeOnClient(
                        client ->
                                new int[] {
                                    client.getWindow().getGuiScaledWidth(),
                                    client.getWindow().getGuiScaledHeight()
                                });
        System.out.println("[STDOUT]: Waypoint screens checked at GUI " + size[0] + "x" + size[1]);
        context.runOnClient(client -> client.gui.setScreen(new WaypointsScreen(null)));
        context.waitForScreen(WaypointsScreen.class);
        context.waitTicks(10);
        if (capture) {
            capture(context, output, "waypoints-screen");
        }
        assertWaypointsColumn(context);
        context.runOnClient(client -> client.gui.setScreen(new WaypointEditScreen(null, null)));
        context.waitForScreen(WaypointEditScreen.class);
        context.waitTicks(10);
        if (capture) {
            capture(context, output, "waypoint-edit-screen");
        }
        assertEditColumn(context);
    }

    private static void capture(
            final ClientGameTestContext context, final Path output, final String name) {
        if (output == null) {
            return;
        }
        try {
            Files.createDirectories(output);
            Files.writeString(
                    output.resolve(name + ".json"), geometry(context), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new AssertionError("Could not write the gridlines geometry", exception);
        }
        context.takeScreenshot(
                TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(output));
    }

    /**
     * The four action buttons share one width, one y and one gap, and the Done button is centred on
     * the same column as the row above it.
     */
    private static void assertWaypointsColumn(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    final List<Button> buttons = buttons(client.gui.screen());
                    final List<Button> row =
                            buttons.stream()
                                    .filter(
                                            button ->
                                                    !button.getMessage().getString().equals("Done"))
                                    .toList();
                    if (row.size() != 4) {
                        throw new AssertionError("Expected 4 action buttons, found " + row.size());
                    }
                    final Button first = row.getFirst();
                    for (Button button : row) {
                        if (button.getWidth() != first.getWidth()) {
                            throw new AssertionError(
                                    "'"
                                            + button.getMessage().getString()
                                            + "' is "
                                            + button.getWidth()
                                            + " px wide, '"
                                            + first.getMessage().getString()
                                            + "' is "
                                            + first.getWidth());
                        }
                        if (button.getY() != first.getY()) {
                            throw new AssertionError(
                                    "'"
                                            + button.getMessage().getString()
                                            + "' sits at y "
                                            + button.getY()
                                            + ", '"
                                            + first.getMessage().getString()
                                            + "' at "
                                            + first.getY());
                        }
                    }
                    for (int index = 1; index < row.size(); index++) {
                        final Button previous = row.get(index - 1);
                        final Button current = row.get(index);
                        final int gap = current.getX() - (previous.getX() + previous.getWidth());
                        if (gap != BUTTON_GAP) {
                            throw new AssertionError(
                                    "Gap before '"
                                            + current.getMessage().getString()
                                            + "' is "
                                            + gap
                                            + " px, expected "
                                            + BUTTON_GAP);
                        }
                    }
                    final Button done =
                            buttons.stream()
                                    .filter(
                                            button ->
                                                    button.getMessage().getString().equals("Done"))
                                    .findFirst()
                                    .orElseThrow(() -> new AssertionError("No Done button"));
                    final int rowCentre =
                            first.getX()
                                    + (row.getLast().getX()
                                                    + row.getLast().getWidth()
                                                    - first.getX())
                                            / 2;
                    final int doneCentre = done.getX() + done.getWidth() / 2;
                    if (Math.abs(rowCentre - doneCentre) > 1) {
                        throw new AssertionError(
                                "The action row is centred at "
                                        + rowCentre
                                        + " px and Done at "
                                        + doneCentre);
                    }
                    for (Button button : buttons) {
                        if (button.getX() < 0
                                || button.getX() + button.getWidth() > client.gui.screen().width) {
                            throw new AssertionError(
                                    "'"
                                            + button.getMessage().getString()
                                            + "' spans "
                                            + button.getX()
                                            + " to "
                                            + (button.getX() + button.getWidth())
                                            + " px, the screen is "
                                            + client.gui.screen().width
                                            + " wide");
                        }
                    }
                });
    }

    /**
     * The edit screen's fields and its buttons share one column: the three coordinate fields
     * together span the name field, and the Save and Cancel pair spans the same width on the same
     * edges.
     */
    private static void assertEditColumn(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    final List<AbstractWidget> widgets = new ArrayList<>();
                    collect(client.gui.screen(), widgets);
                    final List<EditBox> boxes =
                            widgets.stream()
                                    .filter(EditBox.class::isInstance)
                                    .map(EditBox.class::cast)
                                    .toList();
                    if (boxes.size() != 4) {
                        throw new AssertionError("Expected 4 fields, found " + boxes.size());
                    }
                    final EditBox name = boxes.getFirst();
                    final int nameLeft = name.getX();
                    final int nameRight = name.getX() + name.getWidth();
                    final EditBox firstCoordinate = boxes.get(1);
                    final EditBox lastCoordinate = boxes.getLast();
                    if (firstCoordinate.getX() != nameLeft) {
                        throw new AssertionError(
                                "The coordinate row starts at "
                                        + firstCoordinate.getX()
                                        + " px, the name field at "
                                        + nameLeft);
                    }
                    final int coordinateRight = lastCoordinate.getX() + lastCoordinate.getWidth();
                    if (coordinateRight != nameRight) {
                        throw new AssertionError(
                                "The coordinate row ends at "
                                        + coordinateRight
                                        + " px, the name field at "
                                        + nameRight);
                    }
                    final List<Button> buttons =
                            widgets.stream()
                                    .filter(Button.class::isInstance)
                                    .map(Button.class::cast)
                                    .toList();
                    if (buttons.size() != 2) {
                        throw new AssertionError("Expected 2 buttons, found " + buttons.size());
                    }
                    final Button save = buttons.getFirst();
                    final Button cancel = buttons.getLast();
                    if (save.getWidth() != cancel.getWidth()) {
                        throw new AssertionError(
                                "Save is "
                                        + save.getWidth()
                                        + " px wide, Cancel "
                                        + cancel.getWidth());
                    }
                    final int buttonGap = cancel.getX() - (save.getX() + save.getWidth());
                    if (buttonGap != BUTTON_GAP) {
                        throw new AssertionError(
                                "The gap between Save and Cancel is "
                                        + buttonGap
                                        + " px, expected "
                                        + BUTTON_GAP);
                    }
                    if (save.getX() != nameLeft) {
                        throw new AssertionError(
                                "Save starts at " + save.getX() + " px, the fields at " + nameLeft);
                    }
                    final int cancelRight = cancel.getX() + cancel.getWidth();
                    if (cancelRight != nameRight) {
                        throw new AssertionError(
                                "Cancel ends at "
                                        + cancelRight
                                        + " px, the fields at "
                                        + nameRight);
                    }
                    for (Button button : buttons) {
                        if (button.getX() < 0
                                || button.getX() + button.getWidth() > client.gui.screen().width) {
                            throw new AssertionError(
                                    "'"
                                            + button.getMessage().getString()
                                            + "' spans "
                                            + button.getX()
                                            + " to "
                                            + (button.getX() + button.getWidth())
                                            + " px, the screen is "
                                            + client.gui.screen().width
                                            + " wide");
                        }
                    }
                });
    }

    private static List<Button> buttons(final ContainerEventHandler parent) {
        final List<AbstractWidget> widgets = new ArrayList<>();
        collect(parent, widgets);
        return widgets.stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
    }

    private static void collect(
            final ContainerEventHandler parent, final List<? super AbstractWidget> out) {
        for (var listener : parent.children()) {
            if (listener instanceof AbstractWidget widget) {
                out.add(widget);
                if (widget instanceof ContainerEventHandler nested) {
                    collect(nested, out);
                }
            }
        }
    }

    private static String geometry(final ClientGameTestContext context) {
        return context.computeOnClient(
                client -> {
                    final JsonObject root = new JsonObject();
                    root.addProperty("guiWidth", client.gui.screen().width);
                    root.addProperty("guiHeight", client.gui.screen().height);
                    root.addProperty("guiScale", client.getWindow().getGuiScale());
                    root.addProperty("windowWidth", client.getWindow().getWidth());
                    root.addProperty("windowHeight", client.getWindow().getHeight());
                    final List<AbstractWidget> widgets = new ArrayList<>();
                    collect(client.gui.screen(), widgets);
                    final JsonArray array = new JsonArray();
                    for (AbstractWidget widget : widgets) {
                        final JsonObject entry = new JsonObject();
                        entry.addProperty("type", widget.getClass().getSimpleName());
                        entry.addProperty("x", widget.getX());
                        entry.addProperty("y", widget.getY());
                        entry.addProperty("width", widget.getWidth());
                        entry.addProperty("height", widget.getHeight());
                        entry.addProperty("message", widget.getMessage().getString());
                        array.add(entry);
                    }
                    root.add("widgets", array);
                    return new GsonBuilder().setPrettyPrinting().create().toJson(root);
                });
    }
}
