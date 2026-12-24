package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * Draws every HUD element that lists names and values, and fails when a row does not touch both
 * edges of its element, or is one piece of text. An item in front of a row takes the place of its
 * name. A new row or element is checked without a change here. Every fault of a run is reported
 * together.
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

    private static final int ITEM_SIZE = 16;

    /** Longer than the item log takes to see the inventory settle. */
    private static final int ITEM_LOG_TICKS = 15;

    private final List<String> faults = new ArrayList<>();
    private final Set<String> checked = new HashSet<>();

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
                    for (String item :
                            List.of("arrow", "snowball", "egg", "ender_pearl", "wind_charge")) {
                        commands.accept("give @a minecraft:" + item);
                    }
                    commands.accept(
                            "item replace entity @a armor.chest with minecraft:iron_chestplate[damage=150]");
                    commands.accept(
                            "item replace entity @a armor.feet with minecraft:iron_boots[damage=9]");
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
                    final List<CoreSettings> hidden =
                            context.computeOnClient(
                                    _ ->
                                            HudRenderer.REGISTERED_ELEMENTS.stream()
                                                    .map(HudRowsClientGameTest::settings)
                                                    .filter(settings -> !settings.enabled)
                                                    .toList());
                    context.runOnClient(
                            _ -> {
                                hidden.forEach(settings -> settings.enabled = true);
                                config.toggleSprintHudConfig.showInternalValues = true;
                                config.armourInfoHudConfig.showItemNames = true;
                            });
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
                                    hidden.forEach(settings -> settings.enabled = false);
                                    config.toggleSprintHudConfig.showInternalValues = false;
                                    config.armourInfoHudConfig.showItemNames = false;
                                });
                        resize(context, original[0], original[1], original[2]);
                    }
                });
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final String name = settings(element).elementName;
            if (element.listsNamesAndValues() && !this.checked.contains(name)) {
                this.faults.add("The " + name + " showed no row with a name and a value");
            }
        }
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    this.faults.size() + " row faults:\n" + String.join("\n", this.faults));
        }
    }

    private static CoreSettings settings(
            final ICoreHudElement<? extends ICoreSettingsContainer> element) {
        return element.getElementConfig().getCoreSettings();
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
            commands.accept("give @a minecraft:bread");
            context.waitTicks(ITEM_LOG_TICKS);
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
                this.checkRows(client, where + " at yaw " + yaw + " and pitch " + pitch);
                widths.add(width(new PositionHud().getLines()));
            }
        }
        client.player.setYRot(0);
        client.player.setXRot(0);
        if (widths.size() > 1) {
            this.faults.add(where + ": the Position HUD is " + widths + " wide while turning");
        }
    }

    private void checkRows(final Minecraft client, final String where) {
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            if (!element.listsNamesAndValues()) {
                continue;
            }
            final Drawing drawing = new Drawing(client);
            element.extractRenderState(drawing, client.getDeltaTracker());
            if (drawing.rows.isEmpty()) {
                continue;
            }
            final String name = element.getElementConfig().getCoreSettings().elementName;
            final int left = drawing.rows.stream().mapToInt(Row::x).min().orElseThrow();
            final int right = drawing.rows.stream().mapToInt(Row::right).max().orElseThrow();
            boolean hasPair = false;
            for (Row row : drawing.rows) {
                if (!ONE_PIECE.matcher(row.words()).matches()) {
                    hasPair = true;
                    this.checkRow(
                            where + ": " + name,
                            row,
                            left,
                            right,
                            drawing.itemRows.stream()
                                    .anyMatch(y -> y <= row.y && row.y < y + ITEM_SIZE));
                }
            }
            if (hasPair) {
                this.checked.add(name);
            }
            if (element.getElementConfig() instanceof PositionHudConfig
                    && drawing.rows.size() != POSITION_ROWS.size()) {
                this.faults.add(
                        "%s: the Position HUD has %d rows instead of %s"
                                .formatted(where, drawing.rows.size(), POSITION_ROWS));
            }
        }
    }

    private void checkRow(
            final String where,
            final Row row,
            final int left,
            final int right,
            final boolean hasItem) {
        final String text = row.text;
        final String fault;
        if (row.x != left || isSpacing(text.charAt(0)) && !hasItem) {
            fault = "starts away from the left edge";
        } else if (row.right() != right || isSpacing(text.charAt(text.length() - 1))) {
            fault = "ends away from the right edge";
        } else if (text.equals(row.words()) && !hasItem) {
            fault = "is one piece";
        } else {
            return;
        }
        this.faults.add("%s: \"%s\" %s".formatted(where, row.words(), fault));
    }

    private record Row(String text, int x, int y, int width) {
        int right() {
            return this.x + this.width;
        }

        String words() {
            return this.text.replaceAll("[\u2000-\u2008]", "");
        }
    }

    /** Keeps the rows that an element draws, and where it draws items. */
    private static final class Drawing extends GuiGraphicsExtractor {
        private final List<Row> rows = new ArrayList<>();
        private final List<Integer> itemRows = new ArrayList<>();

        Drawing(final Minecraft client) {
            super(client, new GuiRenderState(), 0, 0);
        }

        @Override
        public void text(
                final Font font,
                final FormattedCharSequence row,
                final int x,
                final int y,
                final int color,
                final boolean dropShadow) {
            final StringBuilder text = new StringBuilder();
            row.accept(
                    (_, _, character) -> {
                        text.appendCodePoint(character);
                        return true;
                    });
            if (!text.isEmpty()) {
                this.rows.add(new Row(text.toString(), x, y, font.width(row)));
            }
        }

        @Override
        public void item(final ItemStack stack, final int x, final int y) {
            this.itemRows.add(y);
        }
    }

    private static boolean isSpacing(final char character) {
        return character >= NARROWEST_SPACE && character <= WIDEST_SPACE;
    }

    private static int width(final List<Component> rows) {
        final Font font = Minecraft.getInstance().font;
        return rows.stream().mapToInt(font::width).max().orElse(0);
    }
}
