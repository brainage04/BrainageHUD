package io.github.brainage04.brainagehud.test;

import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.event.ModClickEvents;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.hud.EntityHud;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.FoodHud;
import io.github.brainage04.brainagehud.hud.MotionHud;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.hud.ProjectileHud;
import io.github.brainage04.brainagehud.hud.custom.EnchantInfoHud;
import io.github.brainage04.brainagehud.hud.custom.KeystrokesHud;
import io.github.brainage04.brainagehud.screen.WaypointEditScreen;
import io.github.brainage04.brainagehud.screen.WaypointsScreen;
import io.github.brainage04.brainagehud.util.EnchantmentUtils;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointActions;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.LayoutChecks;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import me.shedaniel.autoconfig.AutoConfigClient;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * Checks the default HUD layout from the smallest GUI a 16:9 window gives up. A 4:3 window can give
 * 320x240, which has no room for the lists beside the hotbar. Each size is checked once with the
 * default elements and once with every element on: nothing covers another element or the hotbar,
 * elements whose numbers change all the time keep still, counts end at the edge of their box, and
 * the HUD editor's buttons stay clear of the elements. Every fault of a run is reported together.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class HudLayoutClientGameTest implements FabricClientGameTest {
    private record GuiSize(int windowWidth, int windowHeight, int scale) {}

    private record Box(String name, int left, int top, int right, int bottom) {
        Box with(final int margin) {
            return new Box(
                    this.name,
                    this.left - margin,
                    this.top - margin,
                    this.right + margin,
                    this.bottom + margin);
        }

        boolean overlaps(final Box other) {
            return this.left < other.right
                    && other.left < this.right
                    && this.top < other.bottom
                    && other.top < this.bottom;
        }

        @Override
        public String toString() {
            return "%s [%d,%d to %d,%d]"
                    .formatted(this.name, this.left, this.top, this.right, this.bottom);
        }
    }

    /** An element's box and the place of every character of its lines that is not in a number. */
    private record Placement(Box box, String labels, List<Integer> labelColumns) {
        @Override
        public String toString() {
            return this.box + " with its labels at " + this.labelColumns;
        }
    }

    private static final List<GuiSize> SIZES =
            List.of(
                    new GuiSize(1280, 720, 3),
                    new GuiSize(960, 540, 2),
                    new GuiSize(1280, 720, 2),
                    new GuiSize(1280, 720, 1));

    /** They only show something while the player looks at a target or fishes. */
    private static final Set<String> SOMETIMES_EMPTY =
            Set.of("Reach HUD", "Fishing HUD", "Subtitles HUD");

    /** On the left of the screen with Number Spacing off, so only their right edge may move. */
    private static final Set<String> WIDTH_FOLLOWS_NUMBERS =
            Set.of("Performance HUD", "Network HUD");

    /** Longer than the item log takes to see the inventory settle. */
    private static final int SETTLE_TICKS = 15;

    private static final int[] FULL_HD_SCALES = {2, 3, 4};

    /** The game itself shows the first one at scale 3 when 4 is set. */
    private static final int[][] WINDOWS = {{1280, 720}, {2560, 1440}};

    private static final int LARGEST_SCALE = 4;
    private static final String LONG_ITEM = "The Longest Name that an Anvil Lets a Player Write";
    private static final String LONG_WAYPOINT = "W".repeat(WaypointActions.MAX_NAME_LENGTH);

    /** These show only text, so that its place can be measured in a picture. */
    private static final Set<String> TEXT_BOXES =
            Set.of(
                    "Position HUD",
                    "Performance HUD",
                    "Network HUD",
                    "Date/Time HUD",
                    "Motion HUD",
                    "Entity HUD",
                    "Food HUD",
                    "Projectile HUD",
                    "Enchant Info HUD",
                    "Toggle Sprint HUD",
                    "Subtitles HUD");

    private static final int OPAQUE = 100;
    private static final int SHADOW = 0x40;

    /** Twice the padding. */
    private static final int BOX_SPACE = 4;

    private static final int TAIL_ROWS = 1;

    /** One name of the list, between commas, slashes and line ends. */
    private static final Pattern NAME = Pattern.compile("[^,/\\n]*\\p{L}[^,/\\n]*");

    /**
     * Their numbers change width all the time, so their boxes and labels must not move with them.
     */
    private static final Set<String> STILL = Set.of("Position HUD", "Motion HUD");

    private static final Pattern SECTIONS = Pattern.compile("C: *(\\p{Nd}+)/ *(\\p{Nd}+).*");
    private static final double BLOCKS_PER_TICK = 0.25;

    /** Enough for a second digit in the Entity HUD and the E counter. */
    private static final int SPAWNED_ENTITIES = 10;

    private static final Pattern COUNT = Pattern.compile(".*: *\\p{Nd}+");
    private static final Pattern LEFT_OUT = Pattern.compile("\\+(\\p{Nd}+) more");

    /** The title, the five groups and the total. */
    private static final int ENTITY_ROWS = 7;

    /** The lines of the Position HUD that take no more room than they need now. */
    private static final Pattern SELDOM_CHANGES = Pattern.compile("(E|Light): .*");

    /** X, Y, Z, C and E are equally wide, and with usual coordinates no wider than this. */
    private static final int VALUE_LINES = 5;

    private static final int POSITION_WIDTH = 85;

    private static final Pattern AXIS = Pattern.compile("[XYZ]: .* \\[\\p{Nd}{2}]");

    /** Enough for the bobber to land. */
    private static final int CAST_TICKS = 60;

    private static final int FISHING_LINES = 3;
    private static final float LOOK_AT_FEET = 60;
    private static final int BOSSES = 4;

    /** With more of them, a small screen may have no place for the date beside the keys. */
    private static final int USUAL_BOSSES = 2;

    private static final int SCORES = 15;

    private static final String ARMOUR = "Armor Info HUD";
    private static final Set<String> LISTS =
            Set.of("Projectile HUD", "Food HUD", "Entity HUD", "Motion HUD");

    // Hud.java:586 and 609-624 (26.3): the item of slot i, and what the game draws beside the
    // hotbar
    private static final int FIRST_ITEM = -88;
    private static final int SLOT_WIDTH = 20;
    private static final int SLOTS = 9;
    private static final int ATTACK_INDICATOR_RIGHT = 115;

    private static final float WOUND_YAW = 3600;
    private static final String EVERY_ELEMENT = "every element";

    // ChatComponent.java:47, 148, 416-428 and ChatScreen.java:275 (26.3), at the default options.
    private static final int CHAT_WIDTH = 328;
    private static final int CHAT_BOTTOM = 40;
    private static final int OPEN_CHAT_HEIGHT = 180;

    private static final List<String> CROWD_EFFECTS =
            List.of("fire_resistance", "night_vision", "jump_boost", "strength", "luck");
    private static final List<String> CROWD_ITEMS =
            List.of(
                    "golden_carrot",
                    "cooked_beef",
                    "apple",
                    "cookie",
                    "snowball",
                    "egg",
                    "ender_pearl",
                    "wind_charge",
                    "enchanted_golden_apple");

    /** From this GUI width on, there is room for the chat beside the lists. */
    private static final int ROOMY_WIDTH = 480;

    /** Up to these GUI heights, the right side has no room for all of its elements. */
    private static final int LOW_HEIGHT = 270;

    private static final int LOWEST_HEIGHT = 240;

    /** Up to this one, boss bars and a scoreboard take the place beside the keys. */
    private static final int CROWDED_HEIGHT = 360;

    /** Enough attack clicks within a second for a second digit. */
    private static final int CLICKS = 12;

    private static final int MOST_BURSTS = 10;

    private final List<String> faults = new ArrayList<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isFilm()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "BrainageHUD layout GameTest",
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    server.runCommand("gamerule spawn_mobs false");
                    server.runCommand("clear @a");
                    server.runCommand("give @a minecraft:diamond_pickaxe[damage=5]");
                    server.runCommand(
                            "item replace entity @a armor.chest with minecraft:iron_chestplate[damage=150]");
                    server.runCommand(
                            "item replace entity @a armor.legs with minecraft:iron_leggings[damage=150]");
                    server.runCommand(
                            "item replace entity @a armor.feet with minecraft:iron_boots[damage=150]");
                    server.runCommand("effect give @a minecraft:speed 9999 1");
                    final int[] original =
                            context.computeOnClient(
                                    client ->
                                            new int[] {
                                                client.getWindow().getWidth(),
                                                client.getWindow().getHeight(),
                                                client.options.guiScale().get()
                                            });
                    final List<CoreSettings> hidden = new ArrayList<>();
                    for (var element : HudRenderer.REGISTERED_ELEMENTS) {
                        final CoreSettings settings = element.getElementConfig().getCoreSettings();
                        if (!settings.enabled) {
                            hidden.add(settings);
                        }
                    }
                    this.checkSubtitlesStayOff(context);
                    try {
                        for (GuiSize size : SIZES) {
                            resize(context, size.windowWidth(), size.windowHeight(), size.scale());
                            this.check(context, server::runCommand, "default elements");
                            context.runOnClient(
                                    _ -> hidden.forEach(settings -> settings.enabled = true));
                            this.check(context, server::runCommand, EVERY_ELEMENT);
                            context.runOnClient(
                                    _ -> hidden.forEach(settings -> settings.enabled = false));
                        }
                        resize(context, 1920, 1080, FULL_HD_SCALES[0]);
                        context.runOnClient(
                                _ -> hidden.forEach(settings -> settings.enabled = true));
                        this.checkTextBoxes(context);
                        for (int scale : FULL_HD_SCALES) {
                            resize(context, 1920, 1080, scale);
                            for (String shown : List.of("default elements", EVERY_ELEMENT)) {
                                context.runOnClient(
                                        _ ->
                                                hidden.forEach(
                                                        settings ->
                                                                settings.enabled =
                                                                        shown.equals(
                                                                                EVERY_ELEMENT)));
                                final String where = shown + " at scale " + scale;
                                this.checkLongestBiome(context, server::runCommand, where);
                                this.checkLongEnchantments(context, server::runCommand, where);
                                this.checkSubtitles(context, where, scale);
                            }
                        }
                        context.runOnClient(
                                _ -> hidden.forEach(settings -> settings.enabled = false));
                        this.checkLongContents(context, server::runCommand, hidden);
                        checkConfigScreenSaves(context);
                        this.checkClicksPerSecond(context);
                        this.checkNudge(context);
                    } finally {
                        context.runOnClient(
                                _ -> {
                                    hidden.forEach(settings -> settings.enabled = false);
                                    // closing the editor saved the elements that were on
                                    ConfigUtils.saveConfigClasses();
                                });
                        resize(context, original[0], original[1], original[2]);
                    }
                });
        if (!this.faults.isEmpty()) {
            this.faults.forEach(fault -> System.out.println("LAYOUT FAULT " + fault));
            throw new AssertionError(this.faults.size() + " layout faults, listed above");
        }
    }

    /** The longest names of a biome, an item and a waypoint. */
    private void checkLongContents(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final List<CoreSettings> hidden) {
        final ModConfig config =
                context.computeOnClient(
                        _ -> io.github.brainage04.brainagehud.util.ConfigUtils.getConfig());
        final String name = "[custom_name=\"" + LONG_ITEM + "\"]";
        commands.accept("item replace entity @a weapon.mainhand with diamond_pickaxe" + name);
        commands.accept("item replace entity @a armor.head with iron_helmet" + name);
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                client -> {
                    setExtraOptions(client, config, true);
                    final String held = client.player.getMainHandItem().getHoverName().getString();
                    if (!held.equals(LONG_ITEM)) {
                        this.faults.add("The item with the long name is " + held);
                    }
                });
        for (int[] window : WINDOWS) {
            for (int scale = 1; scale <= LARGEST_SCALE; scale++) {
                resize(context, window[0], window[1], scale);
                final String size = "%dx%d at scale %d".formatted(window[0], window[1], scale);
                for (boolean isEverything : new boolean[] {false, true}) {
                    context.runOnClient(
                            _ -> hidden.forEach(settings -> settings.enabled = isEverything));
                    final String where =
                            "%s, %s"
                                    .formatted(
                                            isEverything ? EVERY_ELEMENT : "default elements",
                                            size);
                    this.checkLongestBiome(context, commands, where);
                    commands.accept("give @a arrow" + name);
                    context.waitTicks(SETTLE_TICKS);
                    context.runOnClient(_ -> this.checkLongNames(where));
                }
                this.checkWaypointScreens(context, size);
            }
        }
        // a large window draws too slowly for the checks that follow
        resize(context, WINDOWS[0][0], WINDOWS[0][1], LARGEST_SCALE);
        context.runOnClient(client -> setExtraOptions(client, config, false));
        commands.accept("clear @a arrow");
        commands.accept("item replace entity @a weapon.mainhand with diamond_pickaxe[damage=5]");
        commands.accept("item replace entity @a armor.head with iron_helmet[damage=60]");
        context.waitTicks(SETTLE_TICKS);
    }

    /** The names may be cut, but what belongs to them has to be there. */
    private void checkLongNames(final String where) {
        final String start = LONG_ITEM.substring(0, LONG_ITEM.indexOf(' '));
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final String name = element.getElementConfig().getCoreSettings().elementName;
            final List<String> expected =
                    switch (name) {
                        case ConfigDefaults.ENCHANT_INFO_HUD ->
                                List.of(start, "Missing:", "Unbreaking");
                        case ConfigDefaults.ITEM_LOG_HUD -> List.of("Arrow");
                        case ARMOUR -> List.of("1561", "165");
                        default -> List.of();
                    };
            final List<String> drawn = expected.isEmpty() ? expected : drawnLines(element);
            for (String part : expected) {
                if (!isLeftOutWhenLow(name) && drawn.stream().noneMatch(t -> t.contains(part))) {
                    this.faults.add("%s: no \"%s\" in %s %s".formatted(where, part, name, drawn));
                }
            }
        }
    }

    private static Map<String, Integer> hudFrames() {
        final Map<String, Integer> frames = new LinkedHashMap<>();
        for (final ICoreHudElement<?> element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            if (settings.enabled) {
                frames.put(settings.elementName, settings.extractedFrame);
            }
        }
        return frames;
    }

    private void checkWaypointScreens(final ClientGameTestContext context, final String size) {
        context.setScreen(() -> new WaypointsScreen(null));
        final Map<String, Integer> opened = context.computeOnClient(_ -> hudFrames());
        this.checkScreen(context, "no waypoints, " + size);
        context.runOnClient(
                _ -> {
                    final List<Waypoint> waypoints = WaypointStore.current().orElseThrow();
                    waypoints.add(waypoint(LONG_WAYPOINT, "minecraft:overworld"));
                    waypoints.add(waypoint(LONG_WAYPOINT + "2", "example:" + "deep/".repeat(20)));
                    waypoints.getLast().visible = false;
                });
        context.setScreen(() -> new WaypointsScreen(null));
        this.checkScreen(context, "long waypoints, " + size);
        final Map<String, Integer> drawn = context.computeOnClient(_ -> hudFrames());
        drawn.entrySet().removeAll(opened.entrySet());
        if (!drawn.isEmpty()) {
            this.faults.add(size + ": HUD behind waypoints: " + drawn.keySet());
        }
        context.setScreen(
                () ->
                        new WaypointEditScreen(
                                null, WaypointStore.current().orElseThrow().getLast()));
        context.runOnClient(HudLayoutClientGameTest::saveWithTakenName);
        this.checkScreen(context, "a taken name, " + size);
        context.runOnClient(
                client -> {
                    if (!(client.gui.screen() instanceof WaypointEditScreen)) {
                        this.faults.add(size + ": a taken waypoint name was saved");
                    }
                    WaypointStore.current().orElseThrow().clear();
                });
        final Map<String, Integer> closing = context.computeOnClient(_ -> hudFrames());
        context.setScreen(() -> null);
        context.waitTicks(SETTLE_TICKS);
        if (context.computeOnClient(_ -> hudFrames().equals(closing))) {
            this.faults.add(size + ": no HUD after closing waypoints");
        }
    }

    private static Waypoint waypoint(final String name, final String dimension) {
        return new Waypoint(name, new BlockPos(-29999999, 64, -29999999), dimension, 0xFFFFFF);
    }

    private static void saveWithTakenName(final Minecraft client) {
        final Screen screen = client.gui.screen();
        // film-setting: this test is not filmed, so nobody watches the typing
        ((EditBox) screen.children().getFirst()).setValue(LONG_WAYPOINT);
        for (var child : screen.children()) {
            if (child instanceof Button button && button.getMessage().getString().equals("Save")) {
                screen.mouseClicked(
                        new MouseButtonEvent(
                                button.getX() + 1,
                                button.getY() + 1,
                                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)),
                        false);
                return;
            }
        }
        throw new AssertionError("No Save button");
    }

    private void checkScreen(final ClientGameTestContext context, final String where) {
        // the game puts the mouse on the rows, whose tooltip would cover them in the pictures
        context.getInput().setCursorPos(1.0, 1.0);
        context.waitTicks(3);
        context.takeScreenshot("hud-layout-" + where.replace(",", "").replace(' ', '-'));
        context.runOnClient(
                client ->
                        LayoutChecks.screenFaults(client.gui.screen())
                                .forEach(fault -> this.faults.add(where + ": " + fault)));
    }

    /** The longest name makes the left side as wide as it gets. */
    private void checkLongestBiome(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String shown) {
        final Identifier longest =
                context.computeOnClient(
                        client ->
                                client
                                        .level
                                        .registryAccess()
                                        .lookupOrThrow(Registries.BIOME)
                                        .keySet()
                                        .stream()
                                        .max(
                                                Comparator.comparingInt(
                                                        id -> client.font.width(biomeName(id))))
                                        .orElseThrow());
        commands.accept("tp @a 8.5 -60 8.5 0 0");
        commands.accept("fillbiome 0 -64 0 15 -50 15 " + longest);
        context.waitTicks(SETTLE_TICKS);
        final String where = shown + " in the biome with the longest name";
        context.takeScreenshot("hud-layout-" + where.replace(' ', '-'));
        context.runOnClient(
                _ -> {
                    final String row =
                            plain(new PositionHud().getLines().getLast())
                                    .replaceAll("\\p{Z}+", " ");
                    if (!row.equals("Biome: " + biomeName(longest).getString())) {
                        this.faults.add(where + ": the last line is " + row);
                    }
                    this.checkOverlaps(where);
                    for (String name :
                            List.of("Position HUD", "Status Effect HUD", "Enchant Info HUD")) {
                        if (contents(0).stream().noneMatch(box -> box.name.equals(name))) {
                            this.faults.add(where + ": the " + name + " is gone");
                        }
                    }
                });
        commands.accept("fillbiome 0 -64 0 15 -50 15 minecraft:plains");
        context.waitTicks(SETTLE_TICKS);
    }

    /** Every box has the same space above its first letters as below its last ones. */
    private void checkTextBoxes(final ClientGameTestContext context) {
        final HudRendererLibConfig library = context.computeOnClient(_ -> ConfigUtils.getConfig());
        final int opacity = library.backdropOpacity;
        context.runOnClient(_ -> library.backdropOpacity = OPAQUE);
        context.runOnClient(SubtitlesScenario::play);
        context.waitTicks(3);
        final List<Box> boxes = context.computeOnClient(_ -> contents(0));
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        final BufferedImage image;
        try {
            image = ImageIO.read(context.takeScreenshot("hud-layout-text-boxes").toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        context.runOnClient(_ -> library.backdropOpacity = opacity);
        for (Box box : boxes) {
            if (!TEXT_BOXES.contains(box.name)) {
                continue;
            }
            final int top = emptyRows(image, box, scale, true);
            final int bottom = emptyRows(image, box, scale, false);
            System.out.printf(
                    "[STDOUT]: %s has %d empty pixels above and %d below%n", box, top, bottom);
            // the tail of a letter in the last line takes one row of the space below
            if (top != BOX_SPACE * scale || bottom != top && bottom != top - scale * TAIL_ROWS) {
                this.faults.add(
                        "%s: %d empty pixels above and %d below".formatted(box, top, bottom));
            }
            final int left = emptyColumns(image, box, scale, true);
            final int right = emptyColumns(image, box, scale, false);
            if (Math.min(left, right) != BOX_SPACE * scale) {
                this.faults.add(
                        "%s: %d empty pixels at the left and %d at the right"
                                .formatted(box, left, right));
            }
        }
    }

    private static int emptyRows(
            final BufferedImage image, final Box box, final int scale, final boolean isTop) {
        final int height = (box.bottom - box.top) * scale;
        for (int row = 0; row < height; row++) {
            final int y = isTop ? box.top * scale + row : box.bottom * scale - 1 - row;
            for (int x = box.left * scale; x < box.right * scale; x++) {
                if (isText(image.getRGB(x, y))) {
                    return row;
                }
            }
        }
        return height;
    }

    private static int emptyColumns(
            final BufferedImage image, final Box box, final int scale, final boolean isLeft) {
        final int width = (box.right - box.left) * scale;
        for (int column = 0; column < width; column++) {
            final int x = isLeft ? box.left * scale + column : box.right * scale - 1 - column;
            for (int y = box.top * scale; y < box.bottom * scale; y++) {
                if (isText(image.getRGB(x, y))) {
                    return column;
                }
            }
        }
        return width;
    }

    /** Text has a bright channel in every colour, and its shadow is a quarter as bright. */
    private static boolean isText(final int rgb) {
        return Math.max(rgb >> 16 & 0xFF, Math.max(rgb >> 8 & 0xFF, rgb & 0xFF)) > SHADOW;
    }

    private void checkSubtitlesStayOff(final ClientGameTestContext context) {
        context.runOnClient(SubtitlesScenario::forgetSwitch);
        context.waitTicks(3);
        this.faults.addAll(context.computeOnClient(SubtitlesScenario::checkSwitchedOn));
        // film-setting: this test is not filmed, and switches the subtitles off itself
        context.runOnClient(client -> client.options.showSubtitles().set(false));
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                client -> {
                    if (client.options.showSubtitles().get()) {
                        this.faults.add("Show Subtitles is switched on again");
                    }
                    // film-setting: this test is not filmed, and puts the option back
                    client.options.showSubtitles().set(true);
                });
    }

    private void checkSubtitles(
            final ClientGameTestContext context, final String shown, final int scale) {
        context.runOnClient(SubtitlesScenario::playOne);
        context.waitTicks(3);
        context.takeScreenshot("hud-layout-" + shown.replace(' ', '-') + "-with-one-subtitle");
        context.runOnClient(
                client ->
                        SubtitlesScenario.check(client, 1)
                                .forEach(fault -> this.faults.add(shown + ": " + fault)));
        context.runOnClient(SubtitlesScenario::play);
        context.waitTicks(3);
        final String where = shown + " with eight long subtitles";
        context.takeScreenshot("hud-layout-" + where.replace(' ', '-'));
        final int leastRows = scale == FULL_HD_SCALES[0] ? SubtitlesScenario.LONG_SOUNDS.size() : 1;
        context.runOnClient(
                client ->
                        SubtitlesScenario.check(client, leastRows)
                                .forEach(fault -> this.faults.add(where + ": " + fault)));
    }

    /** A golden sword lacks the 30 enchantments of this test's data, 8 of which exclude others. */
    private void checkLongEnchantments(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String shown) {
        commands.accept(
                "item replace entity @a weapon.mainhand with"
                        + " golden_sword[enchantments={sweeping_edge:3}]");
        final var config =
                context.computeOnClient(
                        _ ->
                                io.github.brainage04.brainagehud.util.ConfigUtils.getConfig()
                                        .enchantInfoHudConfig);
        final int usualWidth = config.coreSettings.elementOverrides.maxWidth.value;
        for (boolean compact : new boolean[] {true, false}) {
            for (int maxWidth : new int[] {usualWidth, 0}) {
                context.runOnClient(
                        _ -> {
                            config.compactMode = compact;
                            config.coreSettings.elementOverrides.maxWidth.value = maxWidth;
                        });
                context.waitTicks(SETTLE_TICKS);
                final String where =
                        "%s with a long %s enchantment list %s"
                                .formatted(
                                        shown,
                                        compact ? "compact" : "full",
                                        maxWidth == 0 ? "of any width" : "of the usual width");
                context.takeScreenshot("hud-layout-" + where.replace(' ', '-'));
                context.runOnClient(client -> this.checkEnchantments(client, where, maxWidth));
            }
        }
        context.runOnClient(
                _ -> {
                    config.compactMode = true;
                    config.coreSettings.elementOverrides.maxWidth.value = usualWidth;
                });
        commands.accept("item replace entity @a weapon.mainhand with diamond_pickaxe[damage=5]");
        context.waitTicks(SETTLE_TICKS);
    }

    private void checkEnchantments(final Minecraft client, final String where, final int maxWidth) {
        this.checkOverlaps(where);
        final EnchantInfoHud element =
                HudRenderer.REGISTERED_ELEMENTS.stream()
                        .filter(EnchantInfoHud.class::isInstance)
                        .map(EnchantInfoHud.class::cast)
                        .findFirst()
                        .orElseThrow();
        final String name = element.getElementConfig().coreSettings.elementName;
        if (contents(0).stream().noneMatch(box -> box.name.equals(name))) {
            this.faults.add(where + ": the " + name + " is gone");
            return;
        }
        final List<String> rows =
                element.getLines().stream().map(HudLayoutClientGameTest::plain).toList();
        for (Component row : element.getLines()) {
            if (maxWidth > 0 && client.font.width(row) > maxWidth) {
                this.faults.add("%s: \"%s\" is too wide".formatted(where, plain(row)));
            }
        }
        final Matcher leftOut = LEFT_OUT.matcher(rows.getLast());
        final boolean hasCount = leftOut.matches();
        if (!hasCount && maxWidth > 0) {
            this.faults.add(where + ": no count of what is left out in " + rows);
            return;
        }
        final ItemStack sword = client.player.getMainHandItem();
        final int missing =
                EnchantmentUtils.getMissingEnchantments(
                                client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT),
                                sword,
                                sword.getEnchantments(),
                                io.github.brainage04.brainagehud.util.ConfigUtils.getConfig()
                                        .enchantInfoConfig
                                        .blacklistedEnchantmentIds)
                        .size();
        final String list = String.join("\n", rows.subList(0, rows.size() - (hasCount ? 1 : 0)));
        final String missingNames = list.substring(list.indexOf("Missing:") + "Missing:".length());
        final long listed = NAME.matcher(missingNames).results().count();
        if (listed + (hasCount ? Integer.parseInt(leftOut.group(1)) : 0) != missing) {
            this.faults.add("%s: %s does not add up to %d".formatted(where, rows, missing));
        }
        if (maxWidth > 0 && rows.stream().noneMatch(row -> row.endsWith(" /"))) {
            this.faults.add(where + ": no line ends at a slash in " + rows);
        }
    }

    private static Component biomeName(final Identifier biome) {
        return Component.translatable(biome.toLanguageKey("biome"));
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
        context.waitTicks(5);
    }

    private void check(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String shown) {
        commands.accept("tp @a 8.5 -60 8.5 0 0");
        commands.accept("clear @a minecraft:arrow");
        commands.accept("clear @a minecraft:bread");
        commands.accept("item replace entity @a armor.head with minecraft:iron_helmet[damage=60]");
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(_ -> ModItemLogEvents.log().reset());
        context.waitTicks(SETTLE_TICKS);
        commands.accept("give @a minecraft:arrow 5");
        commands.accept("give @a minecraft:bread 5");
        context.waitTicks(SETTLE_TICKS);

        final String where =
                context.computeOnClient(
                        _ ->
                                "%s at GUI %dx%d"
                                        .formatted(
                                                shown,
                                                HudRenderer.getScaledWidth(),
                                                HudRenderer.getScaledHeight()));
        final String picture = "hud-layout-" + where.replace(' ', '-').toLowerCase();
        this.checkArmour(context, where);
        context.takeScreenshot(picture);
        context.runOnClient(
                _ -> {
                    this.checkOverlaps(where);
                    this.checkEverythingShows(where);
                    this.checkPosition(where);
                    this.checkChat(where);
                    this.checkCorners(where);
                });

        final Map<String, Placement> before = context.computeOnClient(_ -> placements());
        commands.accept("tp @a 1234.5 -60 -1234.5 0 0");
        commands.accept("give @a minecraft:arrow 5");
        commands.accept("give @a minecraft:bread 5");
        commands.accept("item replace entity @a armor.head with minecraft:iron_helmet[damage=160]");
        context.waitTicks(SETTLE_TICKS);
        final Map<String, Placement> after = context.computeOnClient(_ -> placements());
        this.checkStillness(where, before, after);

        context.setScreen(HudElementEditor::new);
        context.waitTicks(3);
        context.takeScreenshot(picture + "-editor");
        context.runOnClient(client -> this.checkEditor(client, where));
        context.runOnClient(client -> ((HudElementEditor) client.gui.screen()).onClose());

        CROWD_EFFECTS.forEach(effect -> commands.accept("effect give @a " + effect + " 600"));
        CROWD_ITEMS.forEach(item -> commands.accept("give @a " + item + " 3"));
        for (int i = 0; i < SPAWNED_ENTITIES; i++) {
            commands.accept("execute at @p run summon minecraft:armor_stand ~ ~ ~-5");
        }
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot(picture + "-crowded");
        context.runOnClient(_ -> this.checkOverlaps(where + " with many effects and items"));
        context.runOnClient(
                _ -> {
                    this.checkEdges(where);
                    this.checkLeftOut(where);
                });
        this.checkAlignments(context, picture, where);
        commands.accept("kill @e[type=minecraft:armor_stand]");
        this.checkReach(context, commands, where);
        this.checkAllOptions(context, picture, where);
        this.checkFishing(context, commands, picture, where);
        commands.accept("effect clear @a");
        commands.accept("effect give @a minecraft:speed 9999 1");
        CROWD_ITEMS.forEach(item -> commands.accept("clear @a " + item));
        this.checkVanillaHud(context, commands, picture, where);
        commands.accept("effect clear @a");
        commands.accept("effect give @a minecraft:speed 9999 1");
    }

    /** A bobber in shallow water gives the widest Fishing HUD. */
    private void checkFishing(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String picture,
            final String where) {
        commands.accept("tp @a 100.5 -60 100.5 0 20");
        commands.accept("item replace entity @a weapon.mainhand with minecraft:fishing_rod");
        commands.accept("effect clear @a");
        commands.accept("effect give @a minecraft:speed infinite 1");
        commands.accept("effect give @a minecraft:luck infinite");
        context.waitTicks(SETTLE_TICKS);
        commands.accept("fill 93 -61 103 108 -61 118 minecraft:water");
        context.waitTicks(SETTLE_TICKS);
        final Box effects = context.computeOnClient(_ -> content("Status Effect HUD"));
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(CAST_TICKS);
        context.runOnClient(client -> client.player.setXRot(LOOK_AT_FEET));
        context.waitTicks(3);
        context.takeScreenshot(picture + "-fishing");
        context.runOnClient(
                _ -> {
                    if (new FishingHud().getLines().size() != FISHING_LINES) {
                        this.faults.add(where + ": the bobber is not in closed water");
                    }
                    if (!effects.equals(content("Status Effect HUD"))) {
                        this.faults.add(
                                "%s: fishing changes %s to %s"
                                        .formatted(where, effects, content("Status Effect HUD")));
                    }
                    final List<Box> boxes = contents(1);
                    this.checkOverlaps(where + " while fishing");
                    final Map<String, Box> shown = new LinkedHashMap<>();
                    boxes.forEach(box -> shown.put(box.name, box));
                    final Box reach = shown.get("Reach HUD");
                    final Box fishing = shown.get("Fishing HUD");
                    final boolean hasRoomForBoth = HudRenderer.getScaledHeight() > LOWEST_HEIGHT;
                    if (reach == null == hasRoomForBoth
                            || fishing == null
                            || !shown.containsKey("Status Effect HUD")) {
                        this.faults.add(
                                "%s: fishing only shows %s".formatted(where, shown.keySet()));
                    } else if (hasRoomForBoth
                            && fishing.top - reach.bottom
                                    < ConfigUtils.getConfig().elementPadding) {
                        this.faults.add(
                                "%s: %s is closer to %s than two lines are"
                                        .formatted(where, fishing, reach));
                    }
                });
        commands.accept("effect give @a minecraft:fire_resistance infinite");
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                _ -> {
                    this.checkOverlaps(where + " while fishing with a long effect");
                    if (content("Status Effect HUD") == null) {
                        this.faults.add(where + ": fishing hides the long effect");
                    }
                });
        context.getInput().pressKey(options -> options.keyUse);
        commands.accept(
                "item replace entity @a weapon.mainhand with minecraft:diamond_pickaxe[damage=5]");
        commands.accept("tp @a 8.5 -60 8.5 0 0");
        context.waitTicks(SETTLE_TICKS);
    }

    private static Box content(final String name) {
        return contents(1).stream().filter(box -> box.name.equals(name)).findFirst().orElse(null);
    }

    /** One slot is free between the hotbar and the armour, two with the attack indicator there. */
    private void checkArmour(final ClientGameTestContext context, final String where) {
        this.checkFirstArmourSlot(context, where, SLOTS + 1);
        context.runOnClient(
                client -> {
                    // film-setting: the armour makes room for the indicator, outside recordings
                    client.options.attackIndicator().set(AttackIndicatorStatus.HOTBAR);
                });
        this.checkFirstArmourSlot(context, where + " with the attack indicator", SLOTS + 2);
        context.runOnClient(
                client -> {
                    final int middle = HudRenderer.getScaledWidth() / 2;
                    if (content(ARMOUR).left < middle + ATTACK_INDICATOR_RIGHT) {
                        this.faults.add(where + ": the armor covers the attack indicator");
                    }
                    // film-setting: back to the default, outside recordings
                    client.options.attackIndicator().set(AttackIndicatorStatus.CROSSHAIR);
                });
        context.waitTicks(3);
    }

    private void checkFirstArmourSlot(
            final ClientGameTestContext context, final String where, final int slot) {
        context.waitTicks(3);
        context.runOnClient(
                _ -> {
                    final int left =
                            HudRenderer.getScaledWidth() / 2 + FIRST_ITEM + slot * SLOT_WIDTH;
                    final Box armour = content(ARMOUR);
                    if (armour.left != left) {
                        this.faults.add("%s: %s must start at %d".formatted(where, armour, left));
                    }
                    this.checkOverlaps(where);
                });
    }

    /** The element nearest to a corner of the screen is as far from one edge as from the other. */
    private void checkCorners(final String where) {
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        final List<Box> boxes = contents(0);
        for (boolean right : new boolean[] {false, true}) {
            for (boolean bottom : new boolean[] {false, true}) {
                if (right && bottom) {
                    this.checkLists(where);
                    continue;
                }
                final ToIntFunction<Box> side = box -> right ? width - box.right : box.left;
                final ToIntFunction<Box> end = box -> bottom ? height - box.bottom : box.top;
                final Box nearest =
                        Collections.min(
                                boxes,
                                Comparator.comparingInt(
                                        box -> side.applyAsInt(box) + end.applyAsInt(box)));
                if (side.applyAsInt(nearest) != end.applyAsInt(nearest)) {
                    this.faults.add(
                            "%s: %s is not equally far from both edges".formatted(where, nearest));
                }
            }
        }
    }

    /** The lists end one margin above the screen's end, or stand on the armour if they meet. */
    private void checkLists(final String where) {
        final Map<String, Box> shown = new LinkedHashMap<>();
        contents(0).forEach(box -> shown.put(box.name, box));
        final Box lists = shown.get("Projectile HUD");
        final Box armour = shown.get(ARMOUR);
        final int margin = ConfigUtils.getConfig().screenMargin;
        final int bottom =
                lists.left < armour.right ? armour.top : HudRenderer.getScaledHeight() - margin;
        if (lists.right != HudRenderer.getScaledWidth() - margin || lists.bottom != bottom) {
            this.faults.add("%s: %s must end at %d".formatted(where, lists, bottom));
        }
    }

    /** The history of the open chat must not cover Toggle Sprint, or the lists beside it. */
    private void checkChat(final String where) {
        final int height = HudRenderer.getScaledHeight();
        final Box history =
                new Box(
                        "the chat history",
                        0,
                        height - CHAT_BOTTOM - OPEN_CHAT_HEIGHT,
                        CHAT_WIDTH,
                        height - CHAT_BOTTOM);
        for (Box box : contents(1)) {
            final boolean besideChat =
                    LISTS.contains(box.name) && HudRenderer.getScaledWidth() > ROOMY_WIDTH;
            if ((besideChat || box.name.equals("Toggle Sprint HUD")) && box.overlaps(history)) {
                this.faults.add("%s: %s is under the chat".formatted(where, box));
            }
        }
    }

    private void checkAllOptions(
            final ClientGameTestContext context, final String picture, final String where) {
        final ModConfig config =
                context.computeOnClient(
                        _ -> io.github.brainage04.brainagehud.util.ConfigUtils.getConfig());
        context.runOnClient(client -> setExtraOptions(client, config, true));
        context.waitTicks(3);
        context.takeScreenshot(picture + "-options");
        context.runOnClient(
                client -> {
                    this.checkOverlaps(where + " with every line on");
                    this.checkSpeedPerTick(client, config.motionHudConfig.decimalPlaces);
                });
        context.runOnClient(client -> setExtraOptions(client, config, false));
        context.waitTicks(3);
    }

    private void checkSpeedPerTick(final Minecraft client, final int decimalPlaces) {
        final LocalPlayer player = client.player;
        final double before = player.xo;
        player.xo = player.getX() + BLOCKS_PER_TICK;
        final List<String> lines =
                new MotionHud().getLines().stream().map(HudLayoutClientGameTest::plain).toList();
        player.xo = before;
        final List<String> expected =
                List.of(
                        speedPerTick("Motion X", -BLOCKS_PER_TICK, decimalPlaces),
                        speedPerTick("Motion Y", 0, decimalPlaces),
                        speedPerTick("Motion Z", 0, decimalPlaces),
                        speedPerTick("Speed", BLOCKS_PER_TICK, decimalPlaces));
        if (!lines.equals(expected)) {
            this.faults.add("The Motion HUD shows %s, not %s".formatted(lines, expected));
        }
    }

    private static String speedPerTick(
            final String label, final double blocksPerTick, final int decimalPlaces) {
        return "%s: %s m/s (%s m/tick)"
                .formatted(
                        label,
                        roundDecimalPlaces(
                                blocksPerTick * SharedConstants.TICKS_PER_SECOND, decimalPlaces),
                        roundDecimalPlaces(blocksPerTick, decimalPlaces));
    }

    /** The options that add a line or widen one, all off by default. */
    private static void setExtraOptions(
            final Minecraft client, final ModConfig config, final boolean on) {
        // the true yaw only shows once the player has turned past a half turn
        client.player.setYRot(client.player.getYRot() + (on ? WOUND_YAW : -WOUND_YAW));
        config.armourInfoHudConfig.showItemNames = on;
        config.armourInfoHudConfig.showMainHand = on;
        config.performanceHudConfig.showRamUsage = on;
        config.performanceHudConfig.showGpuUsage = on;
        config.performanceHudConfig.showGpuFrameTime = on;
        config.performanceHudConfig.showCpuUsage = on;
        config.toggleSprintHudConfig.showInternalValues = on;
        config.motionHudConfig.showBlocksPerTick = on;
        config.positionHudConfig.showTrueYaw = on;
        config.projectileHudConfig.showSlotCounts = on;
        config.foodHudConfig.showSlotCounts = on;
    }

    private void checkLeftOut(final String where) {
        final int foods =
                InventoryCounter.countBy(
                                InventoryCounter.slots(Minecraft.getInstance().player),
                                stack -> stack.has(DataComponents.FOOD),
                                ItemStack::getItem)
                        .size();
        this.checkRows(where, new FoodHud(), foods + 1);
        this.checkRows(where, new EntityHud(), ENTITY_ROWS);
    }

    private void checkRows(
            final String where, final IBasicCoreHudElement<?> element, final int expected) {
        final List<String> lines = drawnLines(element);
        if (lines.isEmpty()) {
            return;
        }
        final Matcher leftOut = LEFT_OUT.matcher(lines.getLast());
        final int rows =
                leftOut.matches()
                        ? lines.size() - 1 + Integer.parseInt(leftOut.group(1))
                        : lines.size();
        if (rows != expected) {
            this.faults.add("%s: %s does not add up to %d rows".formatted(where, lines, expected));
        }
    }

    /** The lines that the element draws, which can be fewer than it has. */
    private static List<String> drawnLines(final ICoreHudElement<?> element) {
        final List<String> lines = new ArrayList<>();
        element.extractRenderState(
                new GuiGraphicsExtractor(Minecraft.getInstance(), new GuiRenderState(), 0, 0) {
                    @Override
                    public void text(
                            final Font font,
                            final FormattedCharSequence line,
                            final int x,
                            final int y,
                            final int colour,
                            final boolean dropShadow) {
                        final StringBuilder text = new StringBuilder();
                        line.accept(
                                (_, _, character) -> {
                                    text.appendCodePoint(character);
                                    return true;
                                });
                        lines.add(text.toString().replaceAll("[\u2000-\u2008]", ""));
                    }
                },
                DeltaTracker.ZERO);
        return lines;
    }

    /** The lists are equally wide, with at least three spaces between a name and its count. */
    private void checkEdges(final String where) {
        final Font font = Minecraft.getInstance().font;
        final int gap = font.width(" ") * (NumberLines.EDGE_GAP_SPACES - 1);
        final Set<Integer> widths = new HashSet<>();
        for (IBasicCoreHudElement<?> element :
                List.of(new FoodHud(), new EntityHud(), new ProjectileHud())) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            if (!settings.enabled || settings.hasNoRoom) {
                continue;
            }
            for (Component line : element.getLines()) {
                final String text = plain(line);
                if (COUNT.matcher(text).matches()) {
                    widths.add(font.width(line));
                    if (font.width(line) < font.width(text) + gap) {
                        this.faults.add("%s: no space in \"%s\"".formatted(where, text));
                    }
                }
            }
        }
        if (widths.size() > 1) {
            this.faults.add("%s: the lists are %s wide".formatted(where, widths));
        }
    }

    /** What the game draws itself: effects, boss bars and a full scoreboard, then all of them. */
    private void checkVanillaHud(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String picture,
            final String where) {
        final var effects =
                context.computeOnClient(
                        _ ->
                                io.github.brainage04.brainagehud.util.ConfigUtils.getConfig()
                                        .statusEffectHudConfig);
        final boolean hides = effects.hideVanillaStatusEffects;
        context.runOnClient(_ -> effects.hideVanillaStatusEffects = false);
        commands.accept("effect clear @a");
        commands.accept("effect give @a minecraft:speed infinite 1");
        commands.accept("effect give @a minecraft:luck infinite");
        commands.accept("effect give @a minecraft:unluck infinite");
        this.checkClear(context, where + " with effects", 0, false);
        context.runOnClient(_ -> effects.hideVanillaStatusEffects = true);
        for (int i = 0; i < USUAL_BOSSES; i++) {
            addBoss(commands, i);
            this.checkClear(context, "%s with %d boss bars".formatted(where, i + 1), i + 1, false);
        }
        commands.accept("scoreboard objectives add layout dummy \"Scores\"");
        for (int i = 0; i < SCORES; i++) {
            commands.accept("scoreboard players set Player_" + (char) ('A' + i) + " layout 100");
        }
        commands.accept("scoreboard objectives setdisplay sidebar layout");
        context.runOnClient(_ -> effects.hideVanillaStatusEffects = false);
        this.checkClear(context, where + " with everything", USUAL_BOSSES, true);
        context.takeScreenshot(picture + "-vanilla-hud");
        for (int i = USUAL_BOSSES; i < BOSSES; i++) {
            addBoss(commands, i);
        }
        this.checkClear(
                context,
                "%s with everything and %d boss bars".formatted(where, BOSSES),
                BOSSES,
                true);
        context.runOnClient(_ -> effects.hideVanillaStatusEffects = true);
        commands.accept("scoreboard objectives setdisplay sidebar");
        this.checkClear(context, "%s with %d boss bars".formatted(where, BOSSES), BOSSES, false);
        commands.accept("scoreboard objectives setdisplay sidebar layout");
        for (int i = 0; i < BOSSES; i++) {
            commands.accept("bossbar remove layout:" + i);
        }
        this.checkClear(context, where + " with a scoreboard", 0, true);
        commands.accept("scoreboard objectives remove layout");
        context.runOnClient(_ -> effects.hideVanillaStatusEffects = hides);
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                _ -> {
                    final CoreSettings keys =
                            io.github.brainage04.brainagehud.util.ConfigUtils.getConfig()
                                    .keystrokesHudConfig
                                    .coreSettings;
                    if (hides && (keys.shiftX != 0 || keys.shiftY != 0)) {
                        this.faults.add(where + ": hidden effects still move the keys");
                    }
                });
    }

    private static void addBoss(final Consumer<String> commands, final int index) {
        commands.accept("bossbar add layout:" + index + " \"Boss\"");
        commands.accept("bossbar set layout:" + index + " players @a");
    }

    private static List<Box> steadyContents() {
        final List<Box> boxes = contents(1);
        boxes.removeIf(box -> box.name.equals("Subtitles HUD"));
        boxes.replaceAll(
                box ->
                        WIDTH_FOLLOWS_NUMBERS.contains(box.name)
                                ? new Box(box.name, box.left, box.top, box.left, box.bottom)
                                : box);
        return boxes;
    }

    private void checkClear(
            final ClientGameTestContext context,
            final String where,
            final int bosses,
            final boolean hasScoreboard) {
        context.waitTicks(SETTLE_TICKS);
        final List<Box> settled = context.computeOnClient(_ -> steadyContents());
        context.waitTicks(3);
        context.runOnClient(
                client -> {
                    final List<Box> boxes = contents(0);
                    final List<Box> steady = steadyContents();
                    if (!steady.equals(settled)) {
                        this.faults.add(
                                "%s: the elements keep moving, from %s to %s"
                                        .formatted(where, settled, steady));
                    }
                    if (boxes.stream().noneMatch(box -> box.name.equals("Status Effect HUD"))
                            && bosses < USUAL_BOSSES) {
                        this.faults.add(where + ": the status effects are gone");
                    }
                    final List<Box> vanillaBoxes = vanillaBoxes(client, bosses, hasScoreboard);
                    this.checkPlacement(
                            where,
                            bosses <= USUAL_BOSSES,
                            bosses > 0
                                    && hasScoreboard
                                    && HudRenderer.getScaledHeight() <= CROWDED_HEIGHT);
                    // the crosshair's own elements keep their place when one is pushed there
                    boxes.removeIf(box -> SOMETIMES_EMPTY.contains(box.name));
                    final int margin = ConfigUtils.getConfig().screenMargin;
                    for (Box vanilla : vanillaBoxes) {
                        for (Box box : boxes) {
                            if (box.overlaps(vanilla.with(margin))) {
                                this.faults.add(
                                        "%s: %s is within %d of %s"
                                                .formatted(where, box, margin, vanilla));
                            }
                        }
                    }
                    this.checkOverlaps(where, SOMETIMES_EMPTY.toArray(String[]::new));
                });
    }

    /**
     * The lists stay or are left out in their order, and the date touches the side of the keys. It
     * goes elsewhere on a small screen where boss bars and a scoreboard take that place.
     */
    private void checkPlacement(
            final String where, final boolean isUsual, final boolean isCrowded) {
        final var config = io.github.brainage04.brainagehud.util.ConfigUtils.getConfig();
        final CoreSettings entities = config.entityHudConfig.coreSettings;
        final CoreSettings food = config.foodHudConfig.coreSettings;
        final CoreSettings projectiles = config.projectileHudConfig.coreSettings;
        if (food.hasNoRoom && entities.enabled && !entities.hasNoRoom && isDrawn(entities)
                || projectiles.hasNoRoom && !food.hasNoRoom && isDrawn(food)) {
            this.faults.add(where + ": the lists are left out in the wrong order");
        }
        final CoreSettings keys = config.keystrokesHudConfig.coreSettings;
        final CoreSettings date = config.dateTimeHudConfig.coreSettings;
        if (keys.hasNoRoom || date.hasNoRoom) {
            if (isUsual
                    && !where.startsWith(EVERY_ELEMENT)
                    && HudRenderer.getScaledHeight() > LOWEST_HEIGHT) {
                this.faults.add(where + ": the keys or the date are gone");
            }
        } else if (!isCrowded
                && (corners(date).right != corners(keys).left
                        || corners(date).top >= corners(keys).bottom
                        || corners(date).bottom <= corners(keys).top)) {
            this.faults.add(
                    "%s: the date is not beside the keys, but at %d,%d to %d,%d beside %d,%d to %d,%d"
                            .formatted(
                                    where,
                                    corners(date).left,
                                    corners(date).top,
                                    corners(date).right,
                                    corners(date).bottom,
                                    corners(keys).left,
                                    corners(keys).top,
                                    corners(keys).right,
                                    corners(keys).bottom));
        }
    }

    private static boolean isDrawn(final CoreSettings settings) {
        final ElementCorners corners = corners(settings);
        return corners.right > corners.left;
    }

    // Hud.java:491-515 and 680-722, BossHealthOverlay.java:57-76 (26.3)
    private static List<Box> vanillaBoxes(
            final Minecraft client, final int bosses, final boolean hasScoreboard) {
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        final List<Box> boxes = new ArrayList<>();
        final boolean hidesEffects =
                io.github.brainage04.brainagehud.util.ConfigUtils.getConfig()
                        .statusEffectHudConfig
                        .hideVanillaStatusEffects;
        if (!hidesEffects) {
            boxes.add(new Box("the good effects", width - 50, 1, width - 1, 25));
            boxes.add(new Box("the bad effect", width - 25, 27, width - 1, 51));
        }
        if (bosses > 0) {
            boxes.add(
                    new Box(
                            "the boss bars",
                            width / 2 - 91,
                            3,
                            width / 2 + 91,
                            17 + 19 * (bosses - 1)));
        }
        if (hasScoreboard) {
            final int rows = SCORES * 9;
            final int bottom = height / 2 + rows / 3;
            boxes.add(
                    new Box(
                            "the scoreboard",
                            width - client.font.width("Player_A: 100") - 5,
                            bottom - rows - 10,
                            width - 1,
                            bottom));
        }
        return boxes;
    }

    private void checkPosition(final String where) {
        final List<String> lines =
                new PositionHud().getLines().stream().map(HudLayoutClientGameTest::plain).toList();
        final List<Matcher> sections =
                lines.stream().map(SECTIONS::matcher).filter(Matcher::matches).toList();
        if (sections.size() != 1
                || Integer.parseInt(sections.getFirst().group(1))
                        > Integer.parseInt(sections.getFirst().group(2))) {
            this.faults.add("%s: the C counter is wrong in %s".formatted(where, lines));
        }
        final Font font = Minecraft.getInstance().font;
        for (Component line : new PositionHud().getLines().subList(0, VALUE_LINES)) {
            final String text = line.getString();
            if (font.width(line) > POSITION_WIDTH
                    || font.width(line) != font.width(new PositionHud().getLines().getFirst())
                    || !text.endsWith(plain(line).substring(plain(line).length() - 1))) {
                this.faults.add(
                        "%s: \"%s\" does not end at the right edge".formatted(where, plain(line)));
            }
        }
        if (lines.stream().filter(AXIS.asMatchPredicate()).count() != 3) {
            this.faults.add("%s: no two digits per chunk position in %s".formatted(where, lines));
        }
    }

    /** The text without the pixel spaces of NumberLines. */
    private static String plain(final Component line) {
        return line.getString().replaceAll("[\u2000-\u2008]", "");
    }

    private void checkAlignments(
            final ClientGameTestContext context, final String picture, final String where) {
        final HudRendererLibConfig config = context.computeOnClient(_ -> ConfigUtils.getConfig());
        final EnumTextAlignment original = config.textAlignment;
        for (EnumTextAlignment alignment : EnumTextAlignment.values()) {
            context.runOnClient(_ -> config.textAlignment = alignment);
            context.waitTicks(3);
            context.takeScreenshot(picture + "-" + alignment.toString().toLowerCase());
            context.runOnClient(_ -> this.checkOverlaps(where + " with alignment " + alignment));
        }
        context.runOnClient(_ -> config.textAlignment = original);
        context.waitTicks(3);
    }

    private void checkReach(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String shown) {
        commands.accept("tp @a 8.5 -60 8.5 0 60");
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                _ -> {
                    final List<Box> boxes = contents(1);
                    if (boxes.stream().noneMatch(box -> box.name.equals("Reach HUD"))) {
                        this.faults.add(shown + ": the Reach HUD shows nothing");
                    }
                    this.checkOverlaps(shown + " while looking at a block");
                });
    }

    /** Saving writes every field of every config class, so one that cannot be written crashes. */
    private static void checkConfigScreenSaves(final ClientGameTestContext context) {
        context.setScreen(() -> AutoConfigClient.getConfigScreen(ModConfig.class, null).get());
        context.waitTick();
        context.runOnClient(
                client -> {
                    ((AbstractConfigScreen) client.gui.screen()).saveAll(false);
                    client.gui.setScreen(null);
                });
        context.waitTick();
    }

    /** An arrow key on an element in the middle of a stack moves the whole stack. */
    private void checkNudge(final ClientGameTestContext context) {
        context.setScreen(HudElementEditor::new);
        context.waitTicks(3);
        final ModConfig config =
                context.computeOnClient(
                        _ -> io.github.brainage04.brainagehud.util.ConfigUtils.getConfig());
        final List<CoreSettings> stack =
                List.of(
                        config.positionHudConfig.coreSettings,
                        config.performanceHudConfig.coreSettings,
                        config.networkHudConfig.coreSettings);
        context.runOnClient(
                client ->
                        ((HudElementEditor) client.gui.screen()).selectedElementIndex =
                                stack.get(1).elementId);
        final List<Integer> before =
                context.computeOnClient(_ -> stack.stream().map(one -> corners(one).top).toList());
        for (int key :
                new int[] {
                    InputConstants.KEY_DOWN, InputConstants.KEY_DOWN, InputConstants.KEY_UP
                }) {
            context.getInput().pressKey(key);
            context.waitTicks(2);
        }
        final List<Integer> after =
                context.computeOnClient(_ -> stack.stream().map(one -> corners(one).top).toList());
        context.runOnClient(
                client -> {
                    stack.getFirst().y = ConfigDefaults.STACK_Y;
                    ((HudElementEditor) client.gui.screen()).onClose();
                });
        if (!after.equals(before.stream().map(top -> top + 1).toList())) {
            this.faults.add(
                    "The left stack went from %s to %s with down, down, up"
                            .formatted(before, after));
        }
    }

    private void checkClicksPerSecond(final ClientGameTestContext context) {
        context.waitTicks(SharedConstants.TICKS_PER_SECOND + 1);
        final int idle = context.computeOnClient(HudLayoutClientGameTest::clicksRowEnd);
        int counted = 0;
        // a busy computer may take longer than the second that the clicks are counted for
        for (int burst = 0; burst < MOST_BURSTS && counted < 10; burst++) {
            for (int i = 0; i < CLICKS; i++) {
                context.getInput().pressKey(options -> options.keyAttack);
            }
            counted = context.computeOnClient(_ -> ModClickEvents.getAttackClicksPerSecond());
        }
        if (counted < 10) {
            this.faults.add("Only %d clicks were counted, so CPS has one digit".formatted(counted));
        }
        final int clicking = context.computeOnClient(HudLayoutClientGameTest::clicksRowEnd);
        context.waitTicks(SharedConstants.TICKS_PER_SECOND + 1);
        final int after = context.computeOnClient(HudLayoutClientGameTest::clicksRowEnd);
        if (idle != clicking || idle != after) {
            this.faults.add(
                    "CPS ends at %d, at %d with two digits, then at %d"
                            .formatted(idle, clicking, after));
        }
    }

    /** The right edge of the last text the Keystrokes HUD draws, which is its clicks row. */
    private static int clicksRowEnd(final Minecraft client) {
        final GuiRenderState drawn = new GuiRenderState();
        final int[] end = {0};
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            if (element instanceof KeystrokesHud) {
                element.extractRenderState(
                        new GuiGraphicsExtractor(client, drawn, 0, 0), DeltaTracker.ZERO);
            }
        }
        drawn.forEachText(
                text -> {
                    if (text.bounds() != null) {
                        end[0] = text.bounds().right();
                    }
                });
        return end[0];
    }

    private void checkOverlaps(final String where, final String... ignored) {
        LayoutChecks.hudFaults(ignored).forEach(fault -> this.faults.add(where + ": " + fault));
    }

    /** The right side has no room for these on a low screen. */
    private static boolean isLeftOutWhenLow(final String name) {
        final int height = HudRenderer.getScaledHeight();
        return switch (name) {
            case "Motion HUD", "Entity HUD", "Item Log HUD" -> height <= LOW_HEIGHT;
            case "Food HUD" -> height <= LOWEST_HEIGHT;
            default -> false;
        };
    }

    private void checkEverythingShows(final String where) {
        final List<Box> boxes = contents(1);
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            if (settings.enabled
                    && !SOMETIMES_EMPTY.contains(settings.elementName)
                    && !isLeftOutWhenLow(settings.elementName)
                    && boxes.stream().noneMatch(box -> box.name.equals(settings.elementName))) {
                this.faults.add("%s: %s shows nothing".formatted(where, settings.elementName));
            }
        }
    }

    private void checkStillness(
            final String where,
            final Map<String, Placement> before,
            final Map<String, Placement> after) {
        before.forEach(
                (name, from) -> {
                    final Placement to = after.get(name);
                    if (to == null || !from.labels.equals(to.labels)) {
                        this.faults.add(
                                "%s: %s changed its words from %s to %s"
                                        .formatted(where, name, from, to));
                    } else if (!from.equals(to)) {
                        this.faults.add(
                                "%s: %s moved with its numbers from %s to %s"
                                        .formatted(where, name, from, to));
                    }
                });
    }

    /** The popup may cover an element, the buttons may not. */
    private void checkEditor(final Minecraft client, final String where) {
        final Screen editor = client.gui.screen();
        final List<Box> elements = contents(1);
        final List<Box> controls = new ArrayList<>();
        for (var child : editor.children()) {
            if (child instanceof AbstractWidget widget) {
                controls.add(
                        new Box(
                                "button \"" + widget.getMessage().getString() + "\"",
                                widget.getX(),
                                widget.getY(),
                                widget.getRight(),
                                widget.getBottom()));
            }
        }
        for (Box control : controls) {
            for (Box element : elements) {
                if (control.overlaps(element)) {
                    this.faults.add(
                            "%s: the editor's %s covers %s".formatted(where, control, element));
                }
            }
        }
    }

    /**
     * The shown elements' boxes, without {@code paddings} times the padding of their backdrops. The
     * last pixel of a line is the empty one behind its last character.
     */
    private static List<Box> contents(final int paddings) {
        final List<Box> boxes = new ArrayList<>();
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            final ElementCorners corners = corners(settings);
            if (settings.enabled && !settings.hasNoRoom && corners.right > corners.left) {
                final int inset = HudRendererLib.getPadding(settings) * 2 * paddings;
                boxes.add(
                        new Box(
                                settings.elementName,
                                corners.left + inset,
                                corners.top + inset,
                                corners.right - inset - (paddings == 0 ? 0 : 1),
                                corners.bottom - inset));
            }
        }
        return boxes;
    }

    private static Map<String, Placement> placements() {
        final Font font = Minecraft.getInstance().font;
        final Map<String, Placement> placements = new LinkedHashMap<>();
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            final ElementCorners corners = corners(settings);
            if (!STILL.contains(settings.elementName)
                    || !settings.enabled
                    || corners.right <= corners.left) {
                continue;
            }
            final StringBuilder labels = new StringBuilder();
            final List<Integer> columns = new ArrayList<>();
            if (element instanceof IBasicCoreHudElement<?> text) {
                for (Component line : text.getLines()) {
                    if (SELDOM_CHANGES.matcher(plain(line)).matches()) {
                        continue;
                    }
                    // Sodium's total changes while chunks load, and moves the slash before it
                    final boolean words = !SECTIONS.matcher(plain(line)).matches();
                    addLabels(font, line.getVisualOrderText(), words, labels, columns);
                }
            }
            placements.put(
                    settings.elementName,
                    new Placement(
                            new Box(
                                    settings.elementName,
                                    corners.left,
                                    corners.top,
                                    corners.right,
                                    corners.bottom),
                            labels.toString(),
                            columns));
        }
        return placements;
    }

    private static void addLabels(
            final Font font,
            final FormattedCharSequence line,
            final boolean words,
            final StringBuilder labels,
            final List<Integer> columns) {
        final int[] x = {0};
        line.accept(
                (_, style, character) -> {
                    if (words && Character.isLetter(character)
                            || (words ? "[](),:/%" : ":").indexOf(character) >= 0) {
                        labels.appendCodePoint(character);
                        columns.add(x[0]);
                    }
                    x[0] += font.width(FormattedCharSequence.codepoint(character, style));
                    return true;
                });
        labels.append('\n');
    }

    private static ElementCorners corners(final CoreSettings settings) {
        return HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
    }
}
