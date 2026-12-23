package io.github.brainage04.brainagehud.test;

import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.event.ModClickEvents;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.hud.EntityHud;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.FoodHud;
import io.github.brainage04.brainagehud.hud.MotionHud;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.hud.ProjectileHud;
import io.github.brainage04.brainagehud.hud.custom.KeystrokesHud;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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
import me.shedaniel.autoconfig.AutoConfigClient;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * Checks the default HUD layout from the smallest GUI a 16:9 window gives up. A 4:3 window can give
 * 320x240, which has no room for the Date/Time HUD between the Position and Keystrokes HUDs. Each
 * size is checked once with the default elements and once with every element on: nothing covers
 * another element or the hotbar, elements whose numbers change all the time keep still, counts end
 * at the edge of their box, and the HUD editor's own text and buttons stay clear of the elements.
 * Every fault of a run is reported together.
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

    // Hud.extractItemHotbar draws the 182x22 bar at the bottom centre (26.3 Hud.java:575).
    private static final int HOTBAR_WIDTH = 182;
    private static final int HOTBAR_HEIGHT = 22;

    /** They only show something while the player looks at a target or fishes. */
    private static final Set<String> SOMETIMES_EMPTY = Set.of("Reach HUD", "Fishing HUD");

    /** On the left of the screen with Number Spacing off, so only their right edge may move. */
    private static final Set<String> WIDTH_FOLLOWS_NUMBERS =
            Set.of("Performance HUD", "Network HUD");

    /** Longer than the item log takes to see the inventory settle. */
    private static final int SETTLE_TICKS = 15;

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

    /** With more of them, a small screen may have no level place for the date beside the keys. */
    private static final int USUAL_BOSSES = 2;

    private static final int SCORES = 15;

    private static final String ARMOUR = "Armour Info HUD";

    // Hud.java:586 and 609-624 (26.3): the item of slot i, and what the game draws beside the
    // hotbar
    private static final int FIRST_ITEM = -88;
    private static final int SLOT_WIDTH = 20;
    private static final int SLOTS = 9;
    private static final int ATTACK_INDICATOR_RIGHT = 115;

    private static final int SHARED_PADDING = 4;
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

    /** From this GUI height on, the boxes the editor highlights are apart as well. */
    private static final int ROOMY_HEIGHT = 270;

    /** With every element on, smaller screens have no free space for the editor's help. */
    private static final int HELP_FITS_HEIGHT = 360;

    /** Enough attack clicks within a second for a second digit. */
    private static final int CLICKS = 12;

    private final List<String> faults = new ArrayList<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (ClientGameTestRecordingSession.isEnabled()) {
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
                        context.runOnClient(_ -> this.checkConfigWithoutNewSettings());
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
            throw new AssertionError(
                    this.faults.size() + " layout faults:\n" + String.join("\n", this.faults));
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
                    this.checkOverlaps(where, contents(1));
                    this.checkEverythingShows(where);
                    this.checkPosition(where);
                    this.checkChat(where);
                    this.checkCorners(where);
                    if (HudRenderer.getScaledHeight() >= ROOMY_HEIGHT) {
                        final List<Box> boxes = contents(0);
                        this.checkInsideScreen(where + " with backdrops", boxes);
                        // The lower padding of the log may reach into the next element's. The lists
                        // use that of the keys as long as no backdrop fills it.
                        boxes.replaceAll(
                                box ->
                                        switch (box.name) {
                                            case "Item Log HUD", "Keystrokes HUD" ->
                                                    new Box(
                                                            box.name,
                                                            box.left,
                                                            box.top,
                                                            box.right,
                                                            box.bottom - SHARED_PADDING);
                                            case ARMOUR ->
                                                    new Box(
                                                            box.name,
                                                            box.left,
                                                            box.top,
                                                            box.right - SHARED_PADDING,
                                                            box.bottom);
                                            default -> box;
                                        });
                        this.checkOverlaps(where + " with backdrops", boxes);
                    }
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
        context.runOnClient(
                _ -> this.checkOverlaps(where + " with many effects and items", contents(1)));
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
                    this.checkOverlaps(where + " while fishing", boxes);
                    final Map<String, Box> shown = new LinkedHashMap<>();
                    boxes.forEach(box -> shown.put(box.name, box));
                    final Box reach = shown.get("Reach HUD");
                    final Box fishing = shown.get("Fishing HUD");
                    if (reach == null
                            || fishing == null
                            || !shown.containsKey("Status Effect HUD")) {
                        this.faults.add(
                                "%s: fishing only shows %s".formatted(where, shown.keySet()));
                    } else if (fishing.top - reach.bottom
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
                    this.checkOverlaps(where + " while fishing with a long effect", contents(1));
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
                        this.faults.add(where + ": the armour covers the attack indicator");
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
                    this.checkOverlaps(where, contents(1));
                });
    }

    /** The element nearest to a corner of the screen is as far from one edge as from the other. */
    private void checkCorners(final String where) {
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        final List<Box> boxes = contents(0);
        // it is beside the hotbar, and the lists are above it where they do not fit beside it
        final Box armour = content(ARMOUR);
        boxes.removeIf(box -> box.name.equals(ARMOUR));
        for (boolean right : new boolean[] {false, true}) {
            for (boolean bottom : new boolean[] {false, true}) {
                final ToIntFunction<Box> side = box -> right ? width - box.right : box.left;
                final ToIntFunction<Box> end = box -> bottom ? height - box.bottom : box.top;
                final Box nearest =
                        Collections.min(
                                boxes,
                                Comparator.comparingInt(
                                        box -> side.applyAsInt(box) + end.applyAsInt(box)));
                final boolean isAboveArmour = right && bottom && nearest.bottom <= armour.top;
                if (!isAboveArmour && side.applyAsInt(nearest) != end.applyAsInt(nearest)) {
                    this.faults.add(
                            "%s: %s is not equally far from both edges".formatted(where, nearest));
                }
            }
        }
    }

    /** The history of the open chat must not cover Motion, Entity or Toggle Sprint. */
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
                    box.name.equals("Entity HUD") || box.name.equals("Motion HUD");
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
                    this.checkOverlaps(where + " with every line on", contents(1));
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
        final List<String> lines =
                element.getLines().stream().map(HudLayoutClientGameTest::plain).toList();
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

    /** The lists are equally wide, with at least three spaces between a name and its count. */
    private void checkEdges(final String where) {
        final Font font = Minecraft.getInstance().font;
        final int gap = font.width(" ") * (NumberLines.EDGE_GAP_SPACES - 1);
        final Set<Integer> widths = new HashSet<>();
        for (IBasicCoreHudElement<?> element :
                List.of(new FoodHud(), new EntityHud(), new ProjectileHud())) {
            if (!element.getElementConfig().getCoreSettings().enabled) {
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
                    final List<Box> boxes = contents(1);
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
                    this.checkPlacement(where, bosses <= USUAL_BOSSES);
                    // the crosshair's own elements keep their place when one is pushed there
                    boxes.removeIf(box -> SOMETIMES_EMPTY.contains(box.name));
                    final int margin = ConfigUtils.getConfig().screenMargin;
                    for (Box vanilla : vanillaBoxes(client, bosses, hasScoreboard)) {
                        for (Box box : boxes) {
                            if (box.overlaps(vanilla.with(margin))) {
                                this.faults.add(
                                        "%s: %s is within %d of %s"
                                                .formatted(where, box, margin, vanilla));
                            }
                        }
                    }
                    this.checkOverlaps(where, boxes);
                });
    }

    /** The lists stay or are left out in their order, and the keys and the date stay level. */
    private void checkPlacement(final String where, final boolean isUsual) {
        final var config = io.github.brainage04.brainagehud.util.ConfigUtils.getConfig();
        final CoreSettings entities = config.entityHudConfig.coreSettings;
        final CoreSettings food = config.foodHudConfig.coreSettings;
        final CoreSettings projectiles = config.projectileHudConfig.coreSettings;
        if (food.hasNoRoom && entities.enabled && !entities.hasNoRoom && isDrawn(entities)
                || projectiles.hasNoRoom && !food.hasNoRoom && isDrawn(food)) {
            this.faults.add(where + ": the lists are left out in the wrong order");
        }
        for (CoreSettings list : List.of(entities, food, projectiles)) {
            if (list.shiftX != 0 || list.shiftY != 0) {
                this.faults.add("%s: %s left its corner".formatted(where, list.elementName));
            }
        }
        final CoreSettings keys = config.keystrokesHudConfig.coreSettings;
        final CoreSettings date = config.dateTimeHudConfig.coreSettings;
        final boolean isOneGone = keys.hasNoRoom || date.hasNoRoom;
        if (isOneGone ? isUsual && !where.startsWith(EVERY_ELEMENT) : keys.shiftY != date.shiftY) {
            this.faults.add(
                    "%s: the keys are %d down and the date %d, or one is gone"
                            .formatted(where, keys.shiftY, date.shiftY));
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
            context.runOnClient(
                    _ -> this.checkOverlaps(where + " with alignment " + alignment, contents(1)));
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
                    this.checkOverlaps(shown + " while looking at a block", boxes);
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

    /** A file that BrainageHUD wrote on HudRendererLib 1.1.1 has no spacing or alignment. */
    private void checkConfigWithoutNewSettings() {
        final Path file = FabricLoader.getInstance().getConfigDir().resolve("brainagehud.json");
        try {
            ConfigUtils.saveConfigClasses();
            final JsonObject config =
                    JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (JsonElement section : config.asMap().values()) {
                if (section.getAsJsonObject().has("coreSettings")) {
                    final JsonObject core =
                            section.getAsJsonObject().getAsJsonObject("coreSettings");
                    core.addProperty("x", core.get("x").getAsInt() + 1);
                    core.getAsJsonObject("elementOverrides").remove("numberSpacing");
                    core.getAsJsonObject("elementOverrides").remove("textAlignment");
                    core.getAsJsonObject("elementOverrides").remove("lines");
                }
            }
            Files.writeString(file, config.toString());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        ConfigUtils.loadConfigClasses();
        final ModConfig defaults = new ModConfig();
        final ModConfig loaded = io.github.brainage04.brainagehud.util.ConfigUtils.getConfig();
        this.checkLoaded(
                defaults.motionHudConfig.coreSettings, loaded.motionHudConfig.coreSettings);
        this.checkLoaded(
                defaults.positionHudConfig.coreSettings, loaded.positionHudConfig.coreSettings);
        this.checkLoaded(defaults.reachHudConfig.coreSettings, loaded.reachHudConfig.coreSettings);
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            element.getElementConfig().getCoreSettings().x--;
        }
        ConfigUtils.saveConfigClasses();
    }

    private void checkLoaded(final CoreSettings defaults, final CoreSettings loaded) {
        if (loaded.x != defaults.x + 1
                || loaded.elementOverrides.numberSpacing != defaults.elementOverrides.numberSpacing
                || loaded.elementOverrides.textAlignment != defaults.elementOverrides.textAlignment
                || !loaded.elementOverrides
                        .lines
                        .all()
                        .keySet()
                        .equals(defaults.elementOverrides.lines.all().keySet())) {
            this.faults.add(
                    "An older config gave %s x %d, spacing %s, alignment %s and lines %s"
                            .formatted(
                                    loaded.elementName,
                                    loaded.x,
                                    loaded.elementOverrides.numberSpacing,
                                    loaded.elementOverrides.textAlignment,
                                    loaded.elementOverrides.lines.all().keySet()));
        }
    }

    /**
     * Status effects are drawn below the Performance HUD, and one key press moves them one unit.
     */
    private void checkNudge(final ClientGameTestContext context) {
        context.setScreen(HudElementEditor::new);
        context.waitTicks(3);
        final int[] tops = new int[5];
        final CoreSettings effects =
                context.computeOnClient(
                        _ ->
                                io.github.brainage04.brainagehud.util.ConfigUtils.getConfig()
                                        .statusEffectHudConfig
                                        .coreSettings);
        final int configured = context.computeOnClient(_ -> effects.y);
        context.runOnClient(
                client -> {
                    tops[0] = corners(effects).top;
                    ((HudElementEditor) client.gui.screen()).selectedElementIndex =
                            effects.elementId;
                });
        for (int i = 1; i < tops.length; i++) {
            final int press = i;
            context.getInput().pressKey(i == 3 ? InputConstants.KEY_UP : InputConstants.KEY_DOWN);
            context.waitTicks(2);
            context.runOnClient(_ -> tops[press] = corners(effects).top);
        }
        context.runOnClient(
                client -> {
                    effects.y = configured;
                    ((HudElementEditor) client.gui.screen()).onClose();
                });
        context.waitTicks(2);
        final int start = tops[0];
        if (start <= configured
                || tops[1] != start + 1
                || tops[2] != start + 2
                || tops[3] != start + 1
                || tops[4] != start + 2) {
            this.faults.add(
                    "The Status Effect HUD, set to y %d, went to %s with down, down, up, down"
                            .formatted(configured, Arrays.toString(tops)));
        }
        this.checkNudgeAgainstNeighbour(context, effects, configured);
    }

    private void checkNudgeAgainstNeighbour(
            final ClientGameTestContext context, final CoreSettings effects, final int configured) {
        context.setScreen(HudElementEditor::new);
        context.waitTicks(3);
        context.runOnClient(
                client ->
                        ((HudElementEditor) client.gui.screen()).selectedElementIndex =
                                effects.elementId);
        final int start = context.computeOnClient(_ -> corners(effects).top);
        for (int key :
                new int[] {InputConstants.KEY_UP, InputConstants.KEY_UP, InputConstants.KEY_DOWN}) {
            context.getInput().pressKey(key);
            context.waitTicks(2);
        }
        final int end = context.computeOnClient(_ -> corners(effects).top);
        context.runOnClient(
                client -> {
                    effects.y = configured;
                    ((HudElementEditor) client.gui.screen()).onClose();
                });
        if (end != start + 1) {
            this.faults.add(
                    "The Status Effect HUD went from %d to %d with up, up, down against its neighbour"
                            .formatted(start, end));
        }
    }

    private void checkClicksPerSecond(final ClientGameTestContext context) {
        context.waitTicks(SharedConstants.TICKS_PER_SECOND + 1);
        final int idle = context.computeOnClient(HudLayoutClientGameTest::clicksRowEnd);
        for (int i = 0; i < CLICKS; i++) {
            context.getInput().pressKey(options -> options.keyAttack);
        }
        final int counted = context.computeOnClient(_ -> ModClickEvents.getAttackClicksPerSecond());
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

    private void checkInsideScreen(final String where, final List<Box> boxes) {
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        for (Box box : boxes) {
            if (box.left < 0 || box.top < 0 || box.right > width || box.bottom > height) {
                this.faults.add("%s: %s leaves the screen".formatted(where, box));
            }
        }
    }

    private void checkOverlaps(final String where, final List<Box> boxes) {
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        this.checkInsideScreen(where, boxes);
        final int hotbarLeft = (width - HOTBAR_WIDTH) / 2;
        boxes.add(
                new Box(
                        "the hotbar",
                        hotbarLeft,
                        height - HOTBAR_HEIGHT,
                        hotbarLeft + HOTBAR_WIDTH,
                        height));
        for (int i = 0; i < boxes.size(); i++) {
            for (Box other : boxes.subList(i + 1, boxes.size())) {
                if (boxes.get(i).overlaps(other)) {
                    this.faults.add("%s: %s overlaps %s".formatted(where, boxes.get(i), other));
                }
            }
        }
    }

    /** The right column has no room for these below the Food HUD of a low screen. */
    private static boolean isLeftOutWhenLow(final String name) {
        final int height = HudRenderer.getScaledHeight();
        return switch (name) {
            case "Motion HUD" -> height <= HELP_FITS_HEIGHT;
            case "Entity HUD" -> height <= ROOMY_HEIGHT;
            default -> false;
        };
    }

    private void checkEverythingShows(final String where) {
        final List<Box> boxes = contents(1);
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            if (settings.enabled
                    && !SOMETIMES_EMPTY.contains(settings.elementName)
                    && !(where.startsWith(EVERY_ELEMENT) && isLeftOutWhenLow(settings.elementName))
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
        // away from every element, over Help, then over each element, which adds its details
        final boolean everyElement = where.startsWith(EVERY_ELEMENT);
        if (!everyElement || HudRenderer.getScaledHeight() >= HELP_FITS_HEIGHT) {
            final AbstractWidget help = (AbstractWidget) editor.children().getLast();
            this.addTexts(client, editor, help.getX() + 1, help.getY() + 1, controls);
        }
        this.addTexts(client, editor, 0, 0, controls);
        for (Box element : elements) {
            this.addTexts(
                    client,
                    editor,
                    (element.left + element.right) / 2,
                    (element.top + element.bottom) / 2,
                    controls);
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

    private void addTexts(
            final Minecraft client,
            final Screen editor,
            final int mouseX,
            final int mouseY,
            final List<Box> controls) {
        final GuiRenderState drawn = new GuiRenderState();
        final GuiGraphicsExtractor graphics =
                new GuiGraphicsExtractor(client, drawn, mouseX, mouseY);
        editor.extractRenderState(graphics, mouseX, mouseY, 0);
        graphics.extractDeferredElements(mouseX, mouseY, 0);
        drawn.forEachText(
                text -> {
                    final ScreenRectangle bounds = text.bounds();
                    if (bounds != null) {
                        controls.add(
                                new Box(
                                        "text",
                                        bounds.left(),
                                        bounds.top(),
                                        bounds.right(),
                                        bounds.bottom()));
                    }
                });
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
