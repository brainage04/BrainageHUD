package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.ReachHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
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

/**
 * Counts the pixels between the end of the crosshair and the start of the box below it in
 * screenshots, and compares them with the screen margin. Every fault of a run is reported together.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class CrosshairGapClientGameTest implements FabricClientGameTest {
    private record GuiSize(int windowWidth, int windowHeight, int scale) {}

    /** The last one has an odd height, which has no middle row. */
    private static final List<GuiSize> SIZES =
            List.of(
                    new GuiSize(1920, 1080, 2),
                    new GuiSize(1920, 1080, 3),
                    new GuiSize(1920, 1080, 4),
                    new GuiSize(1920, 1084, 4));

    // Hud.java:447 (26.3)
    private static final int CROSSHAIR_SIZE = 15;

    /** Less than the backdrop darkens the wall, and more than its texture varies. */
    private static final int TOLERANCE = 25;

    private static final int WIDER_MARGIN = 9;
    private static final int SETTLE_TICKS = 15;

    /** Enough for the bobber to land. */
    private static final int CAST_TICKS = 60;

    private static final int ALL_LINES = 3;
    private static final int EDGE_SWEEPS = 6;

    /** The wall there is in reach too, so that the box shows. */
    private static final int BESIDE_MOB = 25;

    // Hud.java:458 (26.3), and the seven rows of the icon's texture that are not empty
    private static final int READY_ICON_END = -7 + 16 + 7;

    private final List<String> faults = new ArrayList<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isFilm() || MovementScenario.capturing()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "BrainageHUD crosshair gap GameTest",
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    final Consumer<String> commands = server::runCommand;
                    commands.accept("gamerule spawn_mobs false");
                    // the commands below need the place to be loaded
                    commands.accept("tp @a 200.5 -60 200.5 180 20");
                    context.waitTicks(CAST_TICKS);
                    // a plain wall in front, and water for the bobber behind
                    commands.accept("fill 190 -61 204 210 -50 204 minecraft:white_concrete");
                    commands.accept("fill 190 -61 186 210 -61 198 minecraft:water");
                    commands.accept(
                            "item replace entity @a weapon.mainhand with minecraft:fishing_rod");
                    context.waitTicks(SETTLE_TICKS);
                    final int[] original =
                            context.computeOnClient(
                                    client ->
                                            new int[] {
                                                client.getWindow().getWidth(),
                                                client.getWindow().getHeight(),
                                                client.options.guiScale().get()
                                            });
                    try {
                        this.checkReach(context);
                        this.checkIndicator(context, commands);
                        context.getInput().pressKey(options -> options.keyUse);
                        context.waitTicks(CAST_TICKS);
                        this.checkFishing(context, commands);
                    } finally {
                        context.runOnClient(_ -> showAll(ConfigUtils.getConfig()));
                        resize(context, new GuiSize(original[0], original[1], original[2]));
                    }
                });
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    this.faults.size()
                            + " wrong gaps below the crosshair:\n"
                            + String.join("\n", this.faults));
        }
    }

    private void checkReach(final ClientGameTestContext context) {
        lookAtWall(context);
        final ReachHud reach = new ReachHud();
        for (GuiSize size : SIZES) {
            resize(context, size);
            this.check(context, "reach", reach, ALL_LINES);
            context.runOnClient(
                    _ -> {
                        ConfigUtils.getConfig().reachHudConfig.showName = false;
                        ConfigUtils.getConfig().reachHudConfig.showCoordinates = false;
                    });
            this.check(context, "reach-one-line", reach, 1);
            context.runOnClient(_ -> showAll(ConfigUtils.getConfig()));
        }
        final HudRendererLibConfig library =
                context.computeOnClient(
                        _ -> io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig());
        final int margin = library.screenMargin;
        context.runOnClient(_ -> library.screenMargin = WIDER_MARGIN);
        this.check(context, "reach-wider-margin", reach, ALL_LINES);
        context.runOnClient(_ -> library.screenMargin = margin);
    }

    /** The bar after a change of weapon moves nothing, and a target does. */
    private void checkIndicator(
            final ClientGameTestContext context, final Consumer<String> commands) {
        lookAtWall(context);
        context.waitTicks(SETTLE_TICKS);
        final int rest = context.computeOnClient(_ -> reachTop());
        commands.accept("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.waitFor(client -> client.player.getAttackStrengthScale(0) < 1);
        context.waitTicks(3);
        final boolean isCharging =
                context.computeOnClient(client -> client.player.getAttackStrengthScale(0) < 1);
        final int withBar = context.computeOnClient(_ -> reachTop());
        context.takeScreenshot("crosshair-gap-bar");
        if (!isCharging || withBar != rest) {
            this.faults.add(
                    "the bar moves the box from %d to %d, charging: %b"
                            .formatted(rest, withBar, isCharging));
        }
        commands.accept(
                "summon minecraft:zombie 200.5 -60 202.8 {NoAI:1b,Silent:1b,Health:1000f,"
                        + "attributes:[{id:\"minecraft:max_health\",base:1000d}],Tags:[\"gap\"]}");
        context.waitTicks(CAST_TICKS);
        final int belowIcon =
                context.computeOnClient(
                        _ ->
                                HudRenderer.getScaledHeight() / 2
                                        + READY_ICON_END
                                        + io.github.brainage04.hudrendererlib.util.ConfigUtils
                                                .getConfig()
                                                .screenMargin);
        this.checkTop(context, "with the icon", belowIcon);
        context.takeScreenshot("crosshair-gap-ready-icon");
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitFor(client -> client.player.getAttackStrengthScale(0) < 1);
        this.checkTop(context, "after a hit", belowIcon);
        context.waitTicks(3);
        this.checkTop(context, "while the weapon charges", belowIcon);
        context.takeScreenshot("crosshair-gap-after-hit");
        context.waitTicks(CAST_TICKS);
        // off the mob and back, as at its edge
        for (int i = 0; i < EDGE_SWEEPS; i++) {
            final int yaw = i % 2 == 0 ? BESIDE_MOB : 0;
            context.runOnClient(client -> client.player.setYRot(yaw));
            context.waitTicks(3);
            this.checkTop(context, "at the edge of the mob", belowIcon);
        }
        commands.accept("tp @e[tag=gap] 0 -60 0");
        context.runOnClient(client -> client.player.setYRot(0));
        context.waitTicks(CAST_TICKS);
        this.checkTop(context, "after the mob is gone", rest);
        commands.accept("item replace entity @a weapon.mainhand with minecraft:fishing_rod");
        context.runOnClient(
                client -> {
                    client.player.setYRot(180);
                    client.player.setXRot(20);
                });
        context.waitTicks(SETTLE_TICKS);
    }

    private void checkTop(
            final ClientGameTestContext context, final String when, final int expected) {
        final int top = context.computeOnClient(_ -> reachTop());
        if (top != expected) {
            this.faults.add("%s the box starts at %d, not %d".formatted(when, top, expected));
        }
    }

    private static int reachTop() {
        return HudElementEditor.CORE_SETTINGS_ELEMENTS.get(
                        ConfigUtils.getConfig().reachHudConfig.coreSettings.elementId)
                .corners
                .top;
    }

    private void checkFishing(
            final ClientGameTestContext context, final Consumer<String> commands) {
        lookAtWall(context);
        context.runOnClient(
                _ -> ConfigUtils.getConfig().reachHudConfig.coreSettings.enabled = false);
        final FishingHud fishing = new FishingHud();
        for (GuiSize size : SIZES) {
            resize(context, size);
            this.check(context, "fishing", fishing, ALL_LINES);
        }
        commands.accept("fill 190 -61 186 210 -61 198 minecraft:air");
        context.waitTicks(CAST_TICKS);
        for (GuiSize size : SIZES) {
            resize(context, size);
            this.check(context, "fishing-one-line", fishing, 1);
        }
    }

    private static void lookAtWall(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    client.player.setYRot(0);
                    client.player.setXRot(0);
                });
    }

    private static void showAll(final ModConfig config) {
        config.reachHudConfig.coreSettings.enabled = true;
        config.reachHudConfig.showName = true;
        config.reachHudConfig.showCoordinates = true;
    }

    private static void resize(final ClientGameTestContext context, final GuiSize size) {
        context.getInput().resizeWindow(size.windowWidth(), size.windowHeight());
        context.runOnClient(
                client -> {
                    // film-setting: the gap is measured at several GUI scales, outside recordings
                    client.options.guiScale().set(size.scale());
                    client.resizeGui();
                });
    }

    private void check(
            final ClientGameTestContext context,
            final String name,
            final IBasicCoreHudElement<?> element,
            final int lines) {
        context.waitTicks(SETTLE_TICKS);
        final int[] gui =
                context.computeOnClient(
                        client ->
                                new int[] {
                                    HudRenderer.getScaledWidth(),
                                    HudRenderer.getScaledHeight(),
                                    client.getWindow().getGuiScale(),
                                    io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig()
                                            .screenMargin,
                                    element.getLines().size()
                                });
        final String where = "%s at GUI %dx%d, scale %d".formatted(name, gui[0], gui[1], gui[2]);
        final Path screenshot =
                context.takeScreenshot("crosshair-gap-%s-%dx%d".formatted(name, gui[0], gui[1]));
        final BufferedImage image;
        try {
            image = ImageIO.read(screenshot.toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        final int gap = gap(image, gui[0], gui[1], gui[2]);
        final int expected = gui[3] * gui[2];
        System.out.printf(
                "[STDOUT]: crosshair gap, %s: %d pixels, expected %d%n", where, gap, expected);
        if (gui[4] != lines) {
            this.faults.add("%s: %d lines, not %d".formatted(where, gui[4], lines));
        }
        if (gap != expected) {
            this.faults.add("%s: %d pixels, not %d".formatted(where, gap, expected));
        }
    }

    /** Goes down from the middle of the crosshair, over the wall below it, to the box. */
    private static int gap(
            final BufferedImage image, final int guiWidth, final int guiHeight, final int scale) {
        final int column = middle(guiWidth, scale);
        final int start = middle(guiHeight, scale);
        final int wall = image.getRGB(column - CROSSHAIR_SIZE * scale, start);
        int y = start;
        while (y < image.getHeight() && !isAlike(image.getRGB(column, y), wall)) {
            y++;
        }
        final int end = y;
        while (y < image.getHeight() && isAlike(image.getRGB(column, y), wall)) {
            y++;
        }
        if (end == start || y == image.getHeight()) {
            throw new AssertionError("There is no crosshair with a box below it");
        }
        return y - end;
    }

    /** The middle of the crosshair on the screen, for the width or the height of the GUI. */
    private static int middle(final int guiSize, final int scale) {
        return ((guiSize - CROSSHAIR_SIZE) / 2 + CROSSHAIR_SIZE / 2) * scale + scale / 2;
    }

    private static boolean isAlike(final int first, final int second) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((first >> shift & 0xFF) - (second >> shift & 0xFF)) > TOLERANCE) {
                return false;
            }
        }
        return true;
    }
}
