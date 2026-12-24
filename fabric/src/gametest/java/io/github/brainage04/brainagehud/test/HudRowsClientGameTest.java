package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * Lays out every row of every HUD element that lists names and values, and fails when a row does
 * not touch both edges of its element, or is one piece of text. A new row or element is checked
 * without a change here. Every fault of a run is reported together.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class HudRowsClientGameTest implements FabricClientGameTest {
    /** Titles, the count of the rows left out, and the sprint state are one piece on purpose. */
    private static final Pattern ONE_PIECE =
            Pattern.compile(
                    "(Entities|Food|Projectiles):( N/A)?|\\+\\p{Nd}+ more"
                            + "|\\[(Sprinting|Sneaking|Walking) \\((Toggled|Vanilla)\\)]");

    private static final List<String> POSITION_ROWS =
            List.of("X", "Y", "Z", "C", "E", "direction", "rotation", "light", "biome");

    /** NumberLines draws the space between the edges with these (its font spacing.json). */
    private static final char NARROWEST_SPACE = '\u2000';

    private static final char WIDEST_SPACE = '\u2008';

    private static final int SETTLE_TICKS = 5;
    private static final int[] GUI_SCALES = {2, 3, 4};
    private static final int[] YAWS = {0, 45, 90, 135, 180, -135, -90, -45, -1};
    private static final int[] PITCHES = {-90, -7, 0, 90};

    /** From a short name to the longest one. */
    private static final List<String> BIOMES =
            List.of("plains", "savanna", "dark_forest", "windswept_gravelly_hills");

    private final List<String> faults = new ArrayList<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (ClientGameTestRecordingSession.isEnabled()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "BrainageHUD rows GameTest",
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    final Consumer<String> commands = server::runCommand;
                    commands.accept("gamerule spawn_mobs false");
                    commands.accept("give @a minecraft:bread 5");
                    commands.accept("give @a minecraft:arrow 5");
                    final int[] original =
                            context.computeOnClient(
                                    client ->
                                            new int[] {
                                                client.getWindow().getWidth(),
                                                client.getWindow().getHeight(),
                                                client.options.guiScale().get()
                                            });
                    final ModConfig config = context.computeOnClient(_ -> ConfigUtils.getConfig());
                    final CoreSettings position = config.positionHudConfig.coreSettings;
                    final int x = position.x;
                    final boolean internalValues = config.toggleSprintHudConfig.showInternalValues;
                    context.runOnClient(
                            _ -> config.toggleSprintHudConfig.showInternalValues = true);
                    try {
                        for (int scale : GUI_SCALES) {
                            resize(context, 1920, 1080, scale);
                            for (EnumElementAnchor anchor :
                                    List.of(
                                            EnumElementAnchor.TOP_LEFT,
                                            EnumElementAnchor.TOP_RIGHT)) {
                                context.runOnClient(
                                        _ -> {
                                            position.elementAnchor = anchor;
                                            position.x =
                                                    anchor == EnumElementAnchor.TOP_LEFT ? x : -x;
                                        });
                                this.checkEverything(
                                        context, commands, "scale %d %s".formatted(scale, anchor));
                            }
                        }
                    } finally {
                        context.runOnClient(
                                _ -> {
                                    position.elementAnchor = EnumElementAnchor.TOP_LEFT;
                                    position.x = x;
                                    config.toggleSprintHudConfig.showInternalValues =
                                            internalValues;
                                });
                        resize(context, original[0], original[1], original[2]);
                    }
                });
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    this.faults.size() + " row faults:\n" + String.join("\n", this.faults));
        }
    }

    private static void resize(
            final ClientGameTestContext context,
            final int width,
            final int height,
            final int scale) {
        context.getInput().resizeWindow(width, height);
        context.runOnClient(
                client -> {
                    // film-setting: every GUI size is checked, outside recordings
                    client.options.guiScale().set(scale);
                    client.resizeGui();
                });
        context.waitTicks(SETTLE_TICKS);
    }

    private void checkEverything(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String where) {
        for (String biome : BIOMES) {
            commands.accept("fillbiome 0 -64 0 15 -50 15 minecraft:" + biome);
            commands.accept("tp @a 8.5 -60 8.5 0 0");
            context.waitTicks(SETTLE_TICKS);
            context.runOnClient(client -> this.checkTurning(client, where + " in " + biome));
            context.takeScreenshot(
                    "hud-rows-" + (where + " " + biome).replace(' ', '-').toLowerCase());
        }
    }

    /** Every direction and pitch, in one width. */
    private void checkTurning(final Minecraft client, final String where) {
        final Set<Integer> widths = new HashSet<>();
        for (int yaw : YAWS) {
            for (int pitch : PITCHES) {
                client.player.setYRot(yaw);
                client.player.setXRot(pitch);
                this.checkRows(where + " at yaw " + yaw + " and pitch " + pitch);
                widths.add(width(new PositionHud().getLines()));
            }
        }
        client.player.setYRot(0);
        client.player.setXRot(0);
        if (widths.size() > 1) {
            this.faults.add(where + ": the Position HUD is " + widths + " wide while turning");
        }
    }

    private void checkRows(final String where) {
        int elements = 0;
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            if (!(element instanceof IBasicCoreHudElement<?> lister)
                    || !lister.listsNamesAndValues()) {
                continue;
            }
            elements++;
            final String name = lister.getElementConfig().getCoreSettings().elementName;
            final List<Component> rows = lister.getLines();
            final int width = width(rows);
            for (Component row : rows) {
                this.checkRow(where + ": " + name, row, width);
            }
            if (lister.getElementConfig() instanceof PositionHudConfig
                    && rows.size() != POSITION_ROWS.size()) {
                this.faults.add(
                        "%s: the Position HUD has %d rows instead of %s"
                                .formatted(where, rows.size(), POSITION_ROWS));
            }
        }
        if (elements == 0) {
            this.faults.add(where + ": no element lists names and values");
        }
    }

    private void checkRow(final String where, final Component row, final int width) {
        final Font font = Minecraft.getInstance().font;
        final String text = row.getString();
        final String words = text.replaceAll("[\u2000-\u2008]", "");
        if (ONE_PIECE.matcher(words).matches()) {
            return;
        }
        final String fault;
        if (isSpacing(text.charAt(0))) {
            fault = "starts away from the left edge";
        } else if (isSpacing(text.charAt(text.length() - 1))) {
            fault = "ends away from the right edge";
        } else if (font.width(row) != width) {
            fault = "is %d wide instead of %d".formatted(font.width(row), width);
        } else if (text.length() == words.length()) {
            fault = "is one piece";
        } else {
            return;
        }
        this.faults.add("%s: \"%s\" %s".formatted(where, words, fault));
    }

    private static boolean isSpacing(final char character) {
        return character >= NARROWEST_SPACE && character <= WIDEST_SPACE;
    }

    private static int width(final List<Component> rows) {
        final Font font = Minecraft.getInstance().font;
        return rows.stream().mapToInt(font::width).max().orElse(0);
    }
}
