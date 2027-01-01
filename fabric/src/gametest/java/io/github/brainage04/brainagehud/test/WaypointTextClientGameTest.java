package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.config.other.WaypointConfig;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.core.BlockPos;

/**
 * Compares the colour of a waypoint's name and distance on the screen with the colour they are
 * meant to have, in light and in darkness, near and far, and behind a wall. Every fault of a run is
 * reported together.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class WaypointTextClientGameTest implements FabricClientGameTest {
    private static final int NAME_COLOUR = 0xFF55FF;
    private static final int DISTANCE_COLOUR = 0xE0E0E0;
    private static final int TOLERANCE = 3;

    /** Fewer pixels than one letter has, at the smallest size a label gets here. */
    private static final int LEAST_PIXELS = 20;

    private static final int SETTLE_TICKS = 40;
    private static final int NEAR = 8;
    private static final int BEHIND_WALL = 30;
    private static final int FAR = 300;
    private static final BlockPos FEET = new BlockPos(200, -60, 200);

    private final List<String> faults = new ArrayList<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isFilm() || MovementScenario.capturing()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "BrainageHUD waypoint text GameTest",
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    final Consumer<String> commands = server::runCommand;
                    commands.accept("gamerule spawn_mobs false");
                    // film-setting: compares light and dark, outside recordings
                    commands.accept("gamerule advance_time false");
                    commands.accept("tp @a 200.5 -60 200.5 0 0");
                    final boolean[] original = context.computeOnClient(_ -> showOnlyLabels());
                    final CloudStatus clouds =
                            context.computeOnClient(client -> client.options.cloudStatus().get());
                    context.runOnClient(
                            // film-setting: clouds can look like the text, outside recordings
                            client -> client.options.cloudStatus().set(CloudStatus.OFF));
                    try {
                        // film-setting: compares light and dark
                        commands.accept("time set noon");
                        this.check(context, "noon-near", NEAR);
                        this.check(context, "noon-far", FAR);
                        // film-setting: compares light and dark
                        commands.accept("time set midnight");
                        this.check(context, "midnight-near", NEAR);
                        this.check(context, "midnight-far", FAR);
                        commands.accept("fill 190 -61 190 210 -50 215 minecraft:stone outline");
                        this.check(context, "cave-near", NEAR);
                        this.check(context, "cave-behind-wall", BEHIND_WALL);
                        this.check(context, "cave-far", FAR);
                        // film-setting: F1 leaves the labels on
                        context.runOnClient(client -> client.gui.hud.toggle());
                        this.check(context, "hidden-hud", NEAR);
                        // film-setting: F1 leaves the labels on
                        context.runOnClient(client -> client.gui.hud.toggle());
                    } finally {
                        context.runOnClient(
                                client -> {
                                    WaypointStore.current().orElseThrow().clear();
                                    // film-setting: restores the clouds after the check
                                    client.options.cloudStatus().set(clouds);
                                    restore(original);
                                });
                    }
                });
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    this.faults.size()
                            + " waypoint text faults:\n"
                            + String.join("\n", this.faults));
        }
    }

    private static boolean[] showOnlyLabels() {
        final WaypointConfig config = ConfigUtils.getConfig().waypointConfig;
        final boolean[] original = {
            config.showInWorld,
            config.showWorldCentre,
            config.showBeams,
            config.showMarkers,
            config.showLabels,
            config.alwaysShowNames
        };
        restore(new boolean[] {true, false, false, false, true, true});
        return original;
    }

    private static void restore(final boolean[] values) {
        final WaypointConfig config = ConfigUtils.getConfig().waypointConfig;
        config.showInWorld = values[0];
        config.showWorldCentre = values[1];
        config.showBeams = values[2];
        config.showMarkers = values[3];
        config.showLabels = values[4];
        config.alwaysShowNames = values[5];
    }

    private void check(
            final ClientGameTestContext context, final String where, final int distance) {
        context.runOnClient(
                client -> {
                    final List<Waypoint> waypoints = WaypointStore.current().orElseThrow();
                    waypoints.clear();
                    waypoints.add(
                            new Waypoint(
                                    "Test Base",
                                    FEET.south(distance),
                                    client.level.dimension().identifier().toString(),
                                    NAME_COLOUR));
                });
        context.waitTicks(SETTLE_TICKS);
        final Path screenshot = context.takeScreenshot("waypoint-text-" + where);
        final BufferedImage image;
        try {
            image = ImageIO.read(screenshot.toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        this.checkColour(where, "name", image, NAME_COLOUR);
        this.checkColour(where, "distance", image, DISTANCE_COLOUR);
    }

    /** The label is straight ahead, so the HUD elements at the sides stay out of the count. */
    private void checkColour(
            final String where, final String text, final BufferedImage image, final int expected) {
        int pixels = 0;
        int leastDifference = Integer.MAX_VALUE;
        int closest = 0;
        for (int y = image.getHeight() / 10; y < image.getHeight() * 6 / 10; y++) {
            for (int x = image.getWidth() * 3 / 10; x < image.getWidth() * 7 / 10; x++) {
                final int colour = image.getRGB(x, y) & 0xFFFFFF;
                final int difference = difference(colour, expected);
                if (difference <= TOLERANCE) {
                    pixels++;
                }
                if (difference < leastDifference) {
                    leastDifference = difference;
                    closest = colour;
                }
            }
        }
        System.out.printf(
                "[STDOUT]: waypoint text %s %s: %d pixels of #%06X, closest #%06X%n",
                where, text, pixels, expected, closest);
        if (pixels < LEAST_PIXELS) {
            this.faults.add(
                    "%s: the %s has %d pixels of #%06X, the closest is #%06X"
                            .formatted(where, text, pixels, expected, closest));
        }
    }

    /** The largest difference of a colour channel. */
    private static int difference(final int first, final int second) {
        int largest = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            largest =
                    Math.max(largest, Math.abs((first >> shift & 0xFF) - (second >> shift & 0xFF)));
        }
        return largest;
    }
}
