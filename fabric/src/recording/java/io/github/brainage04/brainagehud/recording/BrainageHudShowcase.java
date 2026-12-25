package io.github.brainage04.brainagehud.recording;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.EnumClicksPerSecondFormat;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.hud.EntityHud;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.FoodHud;
import io.github.brainage04.brainagehud.hud.NetworkHud;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.hud.ProjectileHud;
import io.github.brainage04.brainagehud.hud.ReachHud;
import io.github.brainage04.brainagehud.hud.StatusEffectHud;
import io.github.brainage04.brainagehud.hud.ToggleSprintHud;
import io.github.brainage04.brainagehud.hud.custom.EnchantInfoHud;
import io.github.brainage04.brainagehud.screen.WaypointEditScreen;
import io.github.brainage04.brainagehud.screen.WaypointsScreen;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.keys.ModKeys;
import io.github.brainage04.hudrendererlib.util.TextList;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestTyping;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.InputOverlay;
import io.github.brainage04.minecraftmodconventions.PerformanceOverlayPlacement;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * The film of BrainageHUD. The player turns the HUD elements on in the config editor, a few at a
 * time, and uses each group the way it is meant to be used. Where the game shows something of its
 * own, that comes first.
 *
 * <p>Server-side calls build the scenery before the player joins and set the player up between two
 * stages, which the cut removes.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
public final class BrainageHudShowcase {
    private static final String SCENERY = "/brainagehud-scenery.mcfunction";

    /**
     * Above the grass of the flat world (FlatLevelGeneratorSettings.java:215-217 in 26.3). The
     * scenery has its places in numbers, so buildScenery checks this one.
     */
    private static final int GROUND = -60;

    private static final int GUI_SCALE = 2;
    private static final int FILM_WIDTH = 1920;
    private static final int FILM_HEIGHT = 1080;

    /** The ground ends here, in chunks, so that every scene has all of it in view. */
    private static final int GROUND_RADIUS = 15;

    private static final ChunkPos GROUND_CENTRE = new ChunkPos(0, 4);
    private static final int RENDER_DISTANCE = 22;

    /** The yaw and the pitch, at the two edges of one line. */
    private static final Pattern ROTATION = Pattern.compile("-?\\d+\\.\\d+\\s*-?\\d+\\.\\d+");

    /** What the server sends, so that moving between two scenes brings nothing new into view. */
    private static final int LOADED_DISTANCE = 32;

    /** The server still sends this one to the southernmost place, the camp in chunk 0, 9. */
    private static final int NORTHERNMOST_CHUNK = 9 - LOADED_DISTANCE + 1;

    /** Room for the captions, also where the game's effect icons push them down. */
    private static final int CAPTIONS_HEIGHT = 69;

    /** The keyboard, the mouse above it and the space around them, at this film's GUI scale. */
    private static final int KEYBOARD_HEIGHT = 143;

    /** How far the Keystrokes HUD moves down to reach the scoreboard. */
    private static final int BELOW_CAPTIONS = 21;

    /** The Keystrokes and Date/Time HUDs reach this far down below an effect icon. */
    private static final int BELOW_KEYSTROKES = 190;

    private static final int HELD_TICKS = 6;
    private static final int SHOWN_CLICKS = 6;

    private static final String NUMBER_SPACING = "[\u2000-\u2008]";

    /** How far the caption moves down in the scene that opens the game's debug text. */
    private static final int DEBUG_TEXT_CAPTION_TOP = 104;

    private static final Identifier FRAME_COUNTER =
            Identifier.fromNamespaceAndPath("brainagehud-film", "frame_counter");

    // uneven, because the Position HUD shows them, and nobody looks exactly along an axis
    private static final float NORTH = 179.64F;
    private static final float SOUTH = 0.37F;
    private static final float EAST = -89.79F;
    private static final float PITCH = 1.34F;

    private static final Vec3 WALK = new Vec3(2.5D, GROUND, 0.5D);
    private static final Vec3 MOBS = new Vec3(2.5D, GROUND, 48.5D);
    private static final Vec3 FIGHT = new Vec3(2.5D, GROUND, 64.5D);
    private static final Vec3 ITEMS = new Vec3(2.5D, GROUND, 80.5D);
    private static final Vec3 LAKE = new Vec3(2.5D, GROUND, 112.5D);
    private static final Vec3 PUDDLE = new Vec3(34.5D, GROUND, 112.5D);
    private static final Vec3 CAMP = new Vec3(9.5D, GROUND, 146.5D);

    /** Inside a hill behind the other scenes, and within their render distance. */
    private static final Vec3 CAVE = new Vec3(-47.5D, GROUND, 46.5D);

    /** Why a scene is not where the one before it was. */
    private static final Map<Vec3, String> PLACES =
            Map.of(
                    WALK, "The path through three biomes and a hut is here",
                    MOBS, "The animals need open ground and a pool",
                    FIGHT, "The husk needs a place where it reaches the player",
                    ITEMS, "The items lie in a row here",
                    PUDDLE, "The water is shallow here",
                    LAKE, "The water is open here",
                    CAMP, "Waypoints need a wide view",
                    CAVE, "Only a cave is dark");

    private static final double DOOR_X = 33.0D;
    private static final double HUT_X = 37.0D;

    private static final int TURN_TICKS = 13;

    /** To the back, at the pace of the other turns. */
    private static final int WIDE_TURN_TICKS = 26;

    private static final int READING_TICKS = 30;

    /** Far enough that the sound is at the side. */
    private static final float SOUND_BEHIND_DEGREES = 100.0F;

    private static final double GLANCE_REACH = 10.0D;
    private static final int SHORT_TURN_TICKS = 9;
    private static final int AIM_TICKS = 6;
    private static final int MOST_AIMS = 4;
    private static final int SPAWN_TICKS = 3;
    private static final int SETTLED_TICKS = 15;
    private static final int LOOKED_AROUND_TICKS = 5;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int TIMEOUT_TICKS = 200;

    private static final int SLOW_TICK_RATE = 12;
    private static final String TPS = "TPS: ";
    private static final double SWORD_REACH = 2.8D;
    private static final double HUSK_START = 3.8D;

    private static final int INVENTORY_WIDTH = 176;
    private static final int INVENTORY_HEIGHT = 166;
    private static final int SLOT_CENTRE = 8;
    private static final int DROPPED_ITEMS = 6;

    private static final int WAYPOINT_LIST_TOP = 32;
    private static final int WAYPOINT_ROW_HEIGHT = 24;

    private static final String LIBRARY_EDITOR = "Numpad Enter: HudRendererLib's config editor";
    private static final String KEYSTROKES = "Keystrokes HUD";
    private static final String WAYPOINTS = "Waypoints";
    private static final String ENCHANT_INFO = "Enchant Info";
    private static final String HIGHLIGHT = "Highlight Max Level Enchants";
    private static final String FARMING_TOOL = "Rotation Only With Farming Tool";
    private static final String SLOT_COUNTS = "Show Slot Counts";
    private static final String ENABLED = "Enabled";
    private static final String CORE_SETTINGS = "Core Settings";
    private static final String STYLE_OVERRIDES = "Style Overrides";
    private static final String LINES = "Lines";
    private static final String TEXT_ALIGNMENT = "Text Alignment";
    private static final String NUMBER_SPACING_SETTING = "Number Spacing";

    private static final int SCORES = 12;
    private static final String HIDE_BOSS_BAR = "bossbar set film:dragon players";
    private static final String HIDE_SCOREBOARD = "scoreboard objectives setdisplay sidebar";

    private static int drawnFrames;

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final List<String> faults = new ArrayList<>();
    private final ScreenMouse mouse;

    /** Why the next scene starts at another place, or null. */
    private String newPlace;

    private BrainageHudShowcase(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        this.context = context;
        this.server = server;
        this.mouse = new ScreenMouse(context, () -> drawnFrames);
    }

    /** Films every stage, and leaves the mod's config file as it was. */
    public static void film(final ClientGameTestContext context) {
        final Path config =
                context.computeOnClient(
                        client -> client.gameDirectory.toPath().resolve("config/brainagehud.json"));
        try {
            final byte[] before = Files.readAllBytes(config);
            try {
                filmOnServer(context);
            } finally {
                Files.write(config, before);
            }
        } catch (final IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void filmOnServer(final ClientGameTestContext context) {
        if (!ClientGameTestRecordingSession.isEnabled()) {
            context.getInput().resizeWindow(FILM_WIDTH, FILM_HEIGHT);
        }
        final Properties properties = ClientGameTestServers.flatServerProperties();
        properties.setProperty("view-distance", Integer.toString(LOADED_DISTANCE));
        properties.setProperty("difficulty", "normal");
        ClientGameTestServers.withDedicatedServer(
                context,
                properties,
                "BrainageHUD showcase",
                server -> {
                    ClientGameTestStages.allowSettingForTake(
                            context,
                            "guiScale",
                            "Several HUD elements and the config editor need the room of scale 2");
                    ClientGameTestStages.allowSettingForTake(
                            context,
                            "cameraType",
                            "The E counter counts the player in third person only");
                    ClientGameTestStages.allowSettingForTake(
                            context, "renderDistance", "Keep every scene's ground loaded");
                    server.runOnServer(BrainageHudShowcase::buildScenery);
                    context.runOnClient(
                            client -> {
                                client.options.guiScale().set(GUI_SCALE);
                                client.resizeGui();
                                HudElementRegistry.addLast(
                                        FRAME_COUNTER, (graphics, deltaTracker) -> drawnFrames++);
                                configure();
                            });
                },
                server -> new BrainageHudShowcase(context, server).film());
    }

    /**
     * The recorder's keyboard leaves the corner that the scene's own HUD elements or chat need. The
     * lists at the bottom right go above it when it is there.
     */
    private void keyboardOnLeft(final boolean isOnLeft) {
        this.context.runOnClient(
                client -> {
                    InputOverlay.setOnLeft(isOnLeft);
                    ConfigUtils.getConfig().projectileHudConfig.coreSettings.y =
                            ConfigDefaults.BOTTOM_STACK_Y - (isOnLeft ? 0 : KEYBOARD_HEIGHT);
                    ConfigUtils.saveConfig();
                });
    }

    /**
     * The options screens of the game tell the server the shorter distance, which unloads chunks.
     */
    private void loadWholeArea() {
        this.context.runOnClient(
                client -> {
                    client.options.renderDistance().set(LOADED_DISTANCE);
                    client.options.broadcastOptions();
                    client.options.renderDistance().set(RENDER_DISTANCE);
                });
        ClientGameTestWaits.waitForRegionLoaded(
                this.context, 0, NORTHERNMOST_CHUNK, 0, LOADED_DISTANCE - 1, LOAD_TIMEOUT_TICKS);
    }

    private void film() {
        // The server sends chunks only as far as the client last asked for.
        this.context.runOnClient(
                client -> {
                    client.options.renderDistance().set(LOADED_DISTANCE);
                    client.options.broadcastOptions();
                });
        ClientGameTestWaits.waitForWholeView(this.context, SETTLED_TICKS, LOAD_TIMEOUT_TICKS);
        // Not broadcast, so the server keeps sending the larger area.
        this.context.runOnClient(client -> client.options.renderDistance().set(RENDER_DISTANCE));
        this.hideChunkBorders();
        this.server.runOnServer(
                minecraftServer ->
                        minecraftServer.getPlayerList().op(player(minecraftServer).nameAndId()));

        this.moveBelowPanels();
        this.keyboardOnLeft(false);
        this.position();
        this.keyboardOnLeft(true);
        this.mobs();
        this.keyboardOnLeft(false);
        this.performance();
        this.keyboardOnLeft(true);
        this.armourAndEnchantments();
        this.keyboardOnLeft(false);
        this.enchantmentCommands();
        this.statusEffects();
        this.keyboardOnLeft(true);
        this.items();
        this.keyboardOnLeft(false);
        this.fishing();
        this.waypoints();
        this.inventoryStats();
        this.fullbright();
        this.lowerKeystrokes(BELOW_CAPTIONS);
        this.gameHud();
        this.lowerKeystrokes(-BELOW_CAPTIONS);
        this.editor();
        this.keyboardOnLeft(true);
        this.styles();
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    "%d film faults:%n%s"
                            .formatted(this.faults.size(), String.join("\n", this.faults)));
        }
    }

    /** Beside the scoreboard, so that making room for it does not end on the captions. */
    private void lowerKeystrokes(final int distance) {
        this.context.runOnClient(
                client -> {
                    ConfigUtils.getConfig().keystrokesHudConfig.coreSettings.y += distance;
                    ConfigUtils.saveConfig();
                });
    }

    private static boolean hasMadeRoom() {
        final CoreSettings settings = ConfigUtils.getConfig().keystrokesHudConfig.coreSettings;
        return settings.shiftX != 0 || settings.shiftY != 0;
    }

    /** The recorder's debug panel is at the top left, and its captions are at the top right. */
    private void moveBelowPanels() {
        final int panelBottom = ClientGameTestRecorder.performanceOverlayBottom(this.context);
        // a rehearsal has no debug panel
        if (panelBottom == 0 && ClientGameTestRecordingSession.isEnabled()) {
            throw new AssertionError("The recorder has not drawn its debug panel yet");
        }
        this.context.runOnClient(
                client -> {
                    for (final ICoreHudElement<? extends ICoreSettingsContainer> element :
                            HudRenderer.REGISTERED_ELEMENTS) {
                        final CoreSettings settings = element.getElementConfig().getCoreSettings();
                        if (settings.elementAnchor == EnumElementAnchor.TOP_LEFT) {
                            settings.y += panelBottom;
                        } else if (settings.elementAnchor == EnumElementAnchor.TOP_RIGHT) {
                            settings.y += CAPTIONS_HEIGHT;
                        }
                    }
                    ConfigUtils.saveConfig();
                });
    }

    private void position() {
        this.arrange(WALK, EAST, player -> {});
        ClientGameTestRecorder.keepCaptionBelow(this.context, DEBUG_TEXT_CAPTION_TOP);
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.BOTTOM_LEFT);
        this.stage(
                "position.vanilla",
                "Position and direction",
                "Vanilla behavior (the debug screen shows them among other text)",
                () -> {
                    this.click(options -> options.keyDebugModifier);
                    this.rest(READING_TICKS);
                    this.click(options -> options.keyDebugModifier);
                });
        ClientGameTestRecorder.keepCaptionBelow(this.context, 0);
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.TOP_LEFT);
        this.stage(
                "config.always",
                "Numpad Minus: config editor",
                "All HUD elements start off. Date/Time, Keystrokes and Subtitles on, World Center off",
                () -> {
                    this.openConfig();
                    this.mouse.toggle("Show World Center", WAYPOINTS);
                    this.mouse.collapse(WAYPOINTS);
                    this.show();
                    this.mouse.choose(
                            "Clicks Per Second Format",
                            EnumClicksPerSecondFormat.BOTH.toString(),
                            KEYSTROKES);
                    this.mouse.saveConfig();
                });

        this.stage(
                "keystrokes",
                KEYSTROKES,
                "Movement keys, Space and both mouse buttons, with your clicks per second",
                () -> {
                    ClientGameTestStages.allowWalk(
                            this.context, "The movement keys light up while they are held");
                    this.press(options -> options.keyUp);
                    this.press(options -> options.keyLeft);
                    this.press(options -> options.keyDown);
                    this.press(options -> options.keyRight);
                    this.press(options -> options.keyJump);
                    for (int click = 0; click < SHOWN_CLICKS; click++) {
                        this.click(options -> options.keyAttack);
                    }
                    for (int click = 0; click < SHOWN_CLICKS; click++) {
                        this.click(options -> options.keyUse);
                    }
                });
        this.arrange(WALK, EAST, player -> {});
        this.stage(
                "date_time",
                "Date/Time HUD",
                "Date, time and time zone. A setting switches AM and PM off",
                () -> {
                    this.openConfig();
                    this.mouse.toggle("Twelve Hour Format", "Date/Time HUD");
                    this.mouse.collapse("Date/Time HUD");
                    this.mouse.saveConfig();
                });

        this.stage(
                "config.position",
                "Config editor",
                "Position, Motion and Toggle Sprint on, also with the true yaw and blocks per tick",
                () -> {
                    this.openConfig();
                    this.show("Motion HUD", "Position HUD", "Toggle Sprint HUD");
                    this.mouse.toggle("Show Blocks Per Tick", "Motion HUD");
                    this.mouse.collapse("Motion HUD");
                    this.mouse.toggle("Show True Yaw", "Position HUD");
                    this.mouse.collapse("Position HUD");
                    this.mouse.saveConfig();
                });

        this.stage(
                "position.look",
                "Position HUD",
                "Direction and rotation follow the view. The bracket is the yaw the game stores",
                () -> {
                    ClientGameTestStages.allowClosingTurn(
                            this.context,
                            "the direction and the rotation in the Position HUD",
                            "They only change while the player turns");
                    ClientGameTestStages.allowTurn(
                            this.context, "The direction only changes while the player turns");
                    for (final Vec3 side :
                            List.of(
                                    new Vec3(0.3D, 4.0D, 9.0D),
                                    new Vec3(-9.0D, -4.0D, 0.25D),
                                    new Vec3(-0.2D, 2.0D, -9.0D),
                                    new Vec3(90.0D, -3.0D, 0.35D))) {
                        this.turnTo(
                                WALK.add(side).add(0.0D, Avatar.DEFAULT_EYE_HEIGHT, 0.0D),
                                TURN_TICKS);
                        this.rest(2);
                    }
                    this.expect(new PositionHud(), "[270");
                });

        this.arrange(WALK, EAST, player -> {});
        this.stage(
                "position.walk",
                "Position, Motion and Toggle Sprint HUD",
                "Speed, light, biome and movement state while you sneak, walk, sprint and jump",
                () -> {
                    ClientGameTestStages.allowWalk(
                            this.context, "The elements show the speed, the biome and the light");
                    this.pressChunkBorders();
                    final Function<Options, KeyMapping> forward = options -> options.keyUp;
                    this.context.getInput().holdKey(options -> options.keyShift);
                    this.context.getInput().holdKey(forward);
                    this.context.waitTicks(16);
                    this.expect(new ToggleSprintHud(), "[Sneaking (Vanilla)]");
                    this.context.getInput().releaseKey(options -> options.keyShift);
                    this.context.waitTicks(12);
                    this.context.getInput().holdKey(options -> options.keySprint);
                    this.waitForX(9.0D);
                    this.context.getInput().holdKeyFor(options -> options.keyJump, 3);
                    this.expect(new ToggleSprintHud(), "[Sprinting (Vanilla)]");
                    this.waitForX(16.0D);
                    this.expect(new PositionHud(), "Desert");
                    this.context.getInput().holdKeyFor(options -> options.keyJump, 3);
                    this.waitForX(26.0D);
                    this.expect(new PositionHud(), "Snowy Plains");
                    this.waitForX(DOOR_X - 3.0D);
                    this.context.getInput().releaseKey(options -> options.keySprint);
                    this.waitForX(HUT_X);
                    this.context.getInput().releaseKey(forward);
                    this.pressChunkBorders();
                });
        this.arrange(WALK, EAST, player -> {});
        this.stage(
                "sprint.controls",
                "The game's Controls screen",
                "Sneak and Sprint set to Toggle",
                () -> {
                    this.openControls();
                    this.mouse.clickWidget("Sneak: ");
                    this.mouse.clickWidget("Sprint: ");
                    this.rest(6);
                    this.closeControls();
                });
        this.stage(
                "sprint.toggled",
                "Toggle Sprint HUD",
                "With sprint and sneak set to toggle, one press keeps them on",
                () -> {
                    ClientGameTestStages.allowWalk(
                            this.context, "Sprinting only shows while the player moves");
                    this.click(options -> options.keySprint);
                    this.context.getInput().holdKey(options -> options.keyUp);
                    this.context.waitTicks(20);
                    this.expect(new ToggleSprintHud(), "[Sprinting (Toggled)]");
                    this.context.getInput().releaseKey(options -> options.keyUp);
                    this.context.waitTicks(6);
                    this.click(options -> options.keyShift);
                    this.expect(new ToggleSprintHud(), "[Sneaking (Toggled)]");
                    this.rest(6);
                    this.click(options -> options.keyShift);
                    this.click(options -> options.keySprint);
                });
    }

    private void openControls() {
        this.click(InputConstants.KEY_ESCAPE);
        this.context.waitForScreen(PauseScreen.class);
        this.settleCursor();
        this.mouse.clickWidget("Options...");
        this.mouse.clickWidget("Controls...");
        this.context.waitForScreen(ControlsScreen.class);
    }

    private void closeControls() {
        this.mouse.clickWidget("Done");
        this.context.waitForScreen(OptionsScreen.class);
        this.mouse.clickWidget("Done");
        this.context.waitForScreen(PauseScreen.class);
        this.mouse.clickWidget("Back to Game");
        this.context.waitFor(client -> client.gui.screen() == null, TIMEOUT_TICKS);
    }

    private void mobs() {
        this.arrange(
                MOBS,
                SOUTH,
                player -> {
                    // A cow that wanders off makes the camera turn after it.
                    final CompoundTag still = new CompoundTag();
                    still.putBoolean(Mob.TAG_NO_AI, true);
                    final ItemStack cowEgg = new ItemStack(Items.COW_SPAWN_EGG);
                    cowEgg.set(
                            DataComponents.ENTITY_DATA, TypedEntityData.of(EntityTypes.COW, still));
                    give(
                            player,
                            new ItemStack(Items.COD_SPAWN_EGG),
                            cowEgg,
                            new ItemStack(Items.SHULKER_SPAWN_EGG),
                            new ItemStack(Items.STICK),
                            new ItemStack(Items.BAT_SPAWN_EGG),
                            new ItemStack(Items.IRON_HOE));
                    // Monsters leave an invulnerable player alone (Player.java:718 in 26.3).
                    player.getAbilities().invulnerable = true;
                });
        this.stage(
                "config.entity",
                "Entity and Reach on, Motion and Toggle Sprint off",
                "Rotation only with a farming tool",
                () -> {
                    this.openConfig();
                    this.show("Entity HUD", "Position HUD", "Reach HUD");
                    this.mouse.toggle(FARMING_TOOL, "Position HUD");
                    this.mouse.saveConfig();
                });

        this.stage(
                "position.farming",
                "Position HUD",
                "A hoe or an axe in the hand brings the rotation back",
                () -> {
                    this.click(options -> options.keyHotbarSlots[5]);
                    this.context.waitFor(
                            client ->
                                    new PositionHud()
                                            .getLines().stream()
                                                    .anyMatch(
                                                            line ->
                                                                    ROTATION.matcher(words(line))
                                                                            .matches()),
                            TIMEOUT_TICKS);
                    this.rest(READING_TICKS);
                    this.click(options -> options.keyHotbarSlots[0]);
                });

        this.stage(
                "entity.count",
                "Entity HUD and Reach HUD",
                "Loaded entities by group, and the name, distance and coordinates of what you look at",
                () -> {
                    ClientGameTestStages.allowTurn(
                            this.context, "Each animal needs a place of its own");
                    this.spawn(EntityTypes.COD, MOBS.add(1.8D, 0.0D, 2.5D));
                    this.click(options -> options.keyHotbarSlots[1]);
                    this.spawn(EntityTypes.COW, MOBS.add(-0.2D, 0.0D, 3.0D));
                    this.aimAt(EntityTypes.COW, ClientGameTestPlayerActions.VANILLA_ENTITY_REACH);
                    this.expect(new ReachHud(), "Cow");
                    this.rest(16);
                    this.click(options -> options.keyHotbarSlots[2]);
                    this.spawn(EntityTypes.SHULKER, MOBS.add(-2.0D, 0.0D, 3.2D));
                    this.click(options -> options.keyHotbarSlots[3]);
                    this.click(options -> options.keyDrop);
                    this.click(options -> options.keyHotbarSlots[4]);
                    this.spawn(EntityTypes.BAT, MOBS.add(-1.0D, 0.0D, 3.2D));
                    this.expect(new EntityHud(), "Ambient: 1");
                    this.expect(new EntityHud(), "Water Creatures: 1");
                    this.expect(new EntityHud(), "Others: 2");
                });

        this.stage(
                "subtitles",
                "Subtitles HUD",
                "The game's subtitles in an element. The arrow points to a sound out of view",
                () -> {
                    ClientGameTestStages.allowClosingTurn(
                            this.context,
                            "the arrow beside a subtitle",
                            "It only shows for a sound out of view");
                    ClientGameTestStages.allowTurn(
                            this.context, "The arrow only shows for a sound out of view");
                    ClientGameTestStages.allowNewStart(
                            this.context, "It goes on with the animals of the scene before");
                    this.click(options -> options.keyHotbarSlots[3]);
                    this.aimAt(EntityTypes.COW, ClientGameTestPlayerActions.VANILLA_ENTITY_REACH);
                    this.click(options -> options.keyAttack);
                    this.context.waitFor(client -> showsSubtitles(), TIMEOUT_TICKS);
                    final Vec2 view =
                            this.context.computeOnClient(
                                    client -> client.player.getRotationVector());
                    this.turnTo(this.ahead(0.0F, view.y + SOUND_BEHIND_DEGREES), WIDE_TURN_TICKS);
                    this.rest(10);
                    this.turnTo(this.ahead(view.x, view.y), WIDE_TURN_TICKS);
                });

        this.stage(
                "position.entities",
                "Position HUD: E counter",
                "Drawn entities out of loaded ones. In third person you are drawn too",
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "It goes on with the animals of the scene before");
                    this.click(options -> options.keyTogglePerspective);
                });
        // back to first person, through the view from the front, which turns the camera at once
        this.click(options -> options.keyTogglePerspective);
        this.click(options -> options.keyTogglePerspective);
    }

    private static boolean showsSubtitles() {
        final CoreSettings settings = ConfigUtils.getConfig().subtitlesHudConfig.coreSettings;
        final ElementCorners box = HudSpace.corners(settings);
        return box != null && box.right > box.left;
    }

    private void performance() {
        this.arrange(MOBS, SOUTH, player -> {});
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.HIDDEN);
        this.stage(
                "config.performance",
                "Network and Performance on, the others off",
                "RAM, CPU and GPU values",
                () -> {
                    this.openConfig();
                    this.show("Network HUD", "Performance HUD");
                    this.mouse.toggle("Show RAM Usage", "Performance HUD");
                    this.mouse.toggle("Show CPU Usage", "Performance HUD");
                    this.mouse.toggle("Show GPU Usage", "Performance HUD");
                    this.mouse.toggle("Show GPU Frame Time", "Performance HUD");
                    this.mouse.saveConfig();
                });

        this.stage(
                "performance.network",
                "Performance HUD and Network HUD",
                "Frame rate, memory, GPU and CPU. TPS turns red when the server slows down",
                () -> {
                    this.type("tick rate " + SLOW_TICK_RATE);
                    this.context.waitFor(
                            client ->
                                    new NetworkHud()
                                            .getLines().stream()
                                                    .map(BrainageHudShowcase::words)
                                                    .filter(line -> line.startsWith(TPS))
                                                    .map(line -> line.substring(TPS.length()))
                                                    .anyMatch(
                                                            tps ->
                                                                    Double.parseDouble(tps)
                                                                            <= SLOW_TICK_RATE),
                            TIMEOUT_TICKS);
                    this.rest(READING_TICKS);
                    this.type("tick rate " + SharedConstants.TICKS_PER_SECOND);
                });
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.TOP_LEFT);
    }

    private void armourAndEnchantments() {
        this.arrange(
                FIGHT,
                SOUTH,
                player -> {
                    give(
                            player,
                            nearlyBroken(Items.IRON_SWORD),
                            enchanted(player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 5),
                            new ItemStack(Items.HUSK_SPAWN_EGG));
                    player.setItemSlot(EquipmentSlot.HEAD, nearlyBroken(Items.IRON_HELMET));
                    player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                    player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                });
        this.stage(
                "armour.vanilla",
                "Armor and held items",
                "Vanilla behavior (the inventory shows a bar, without the uses left)",
                () -> {
                    this.click(options -> options.keyInventory);
                    this.context.waitForScreen(InventoryScreen.class);
                    ClientGameTestMouse.glideTo(
                            this.context, this.menuSlot(InventoryMenu.ARMOR_SLOT_START));
                    this.rest(6);
                    this.click(options -> options.keyInventory);
                });
        this.stage(
                "config.armour",
                "Config editor",
                "Armor Info on, with both hands. Network and Performance off",
                () -> {
                    this.openConfig();
                    this.show("Armor Info HUD");
                    this.mouse.toggle("Show Main Hand", "Armor Info HUD");
                    this.mouse.toggle("Show Off Hand", "Armor Info HUD");
                    this.mouse.saveConfig();
                });

        // The husk's hits show the icon of Hunger, which moves the caption down.
        ClientGameTestRecorder.keepCaptionBelow(this.context, BELOW_KEYSTROKES);
        this.stage(
                "armour.fight",
                "Armor Info HUD",
                "Durability of your armor and both hands. A broken item leaves the list",
                () -> {
                    ClientGameTestStages.allowTurn(this.context, "The husk moves while it fights");
                    this.click(options -> options.keyHotbarSlots[2]);
                    this.spawn(EntityTypes.HUSK, FIGHT.add(0.0D, 0.0D, HUSK_START));
                    // By itself it looks for a player only on some ticks
                    // (NearestAttackableTargetGoal.java:50
                    // in 26.3), and stands still until then.
                    this.server.runOnServer(
                            minecraftServer -> {
                                final ServerPlayer player = player(minecraftServer);
                                player.level()
                                        .getEntities(EntityTypes.HUSK, Entity::isAlive)
                                        .forEach(husk -> husk.setTarget(player));
                            });
                    this.click(options -> options.keyHotbarSlots[0]);
                    this.context.waitFor(
                            client -> client.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
                            TIMEOUT_TICKS);
                    this.hitHusk();
                    this.context.waitFor(
                            client -> client.player.getMainHandItem().isEmpty(), TIMEOUT_TICKS);
                    this.context.waitTicks(4);
                    this.click(options -> options.keyHotbarSlots[1]);
                    this.context.waitTicks(10);
                    while (this.lives(EntityTypes.HUSK)) {
                        this.hitHusk();
                        this.context.waitTicks(13);
                    }
                    this.click(options -> options.keySwapOffhand);
                });
        ClientGameTestRecorder.keepCaptionBelow(this.context, 0);

        this.armourStyle();

        this.arrange(
                FIGHT,
                SOUTH,
                player -> give(player, new ItemStack(Items.IRON_SWORD), enchantedPickaxe(player)));
        this.stage(
                "config.enchant",
                "Config editor",
                "Enchant Info HUD on, Armor Info and the tooltip highlight off",
                () -> {
                    this.openConfig();
                    this.mouse.toggle(HIGHLIGHT, ENCHANT_INFO);
                    this.mouse.collapse(ENCHANT_INFO);
                    this.show("Enchant Info HUD");
                    this.mouse.saveConfig();
                });
        this.keyboardOnLeft(false);
        this.stage(
                "enchant.held",
                "Enchant Info HUD",
                "What the held item has and what it is missing. K switches between compact and full",
                () -> {
                    this.expect(new EnchantInfoHud(), "Iron Sword");
                    this.click(options -> options.keyHotbarSlots[1]);
                    this.expect(new EnchantInfoHud(), "Diamond Pickaxe");
                    this.rest(20);
                    this.click(options -> key("key.brainagehud.toggleEnchantInfoCompact"));
                    this.rest(READING_TICKS);
                    this.click(options -> key("key.brainagehud.toggleEnchantInfoCompact"));
                });

        this.tooltip("off", "Vanilla behavior (every level looks the same)");
        this.stage(
                "config.tooltip",
                "Config editor",
                HIGHLIGHT + " on (default)",
                () -> {
                    this.openConfig();
                    this.mouse.toggle(HIGHLIGHT, ENCHANT_INFO);
                    this.mouse.saveConfig();
                });
        this.tooltip("on", "Enchantments at their maximum level are bold");
    }

    private void tooltip(final String id, final String subtitle) {
        this.stage(
                "tooltip." + id,
                "Item tooltips",
                subtitle,
                () -> {
                    this.click(options -> options.keyInventory);
                    this.context.waitForScreen(InventoryScreen.class);
                    ClientGameTestMouse.glideTo(
                            this.context, this.menuSlot(InventoryMenu.USE_ROW_SLOT_START + 1));
                    this.rest(6);
                    this.click(options -> options.keyInventory);
                });
    }

    private void enchantmentCommands() {
        this.arrange(FIGHT, SOUTH, player -> give(player, new ItemStack(Items.CROSSBOW)));
        this.command(
                "enchants.get",
                "getenchants",
                "Every enchantment the held item can get, with the ones that conflict in groups");
        this.command(
                "enchants.info",
                "getenchantinfo multishot",
                "An enchantment's ID, maximum level, conflicts and items");

        this.arrange(FIGHT, SOUTH, player -> give(player, new ItemStack(Items.IRON_SWORD)));
        // The default blacklist fills the chat, and the scene is about one entry.
        this.context.runOnClient(
                client ->
                        ConfigUtils.getConfig().enchantInfoConfig.blacklistedEnchantmentIds =
                                new ArrayList<>(
                                        List.of(
                                                "minecraft:binding_curse",
                                                "minecraft:vanishing_curse")));
        this.expect(new EnchantInfoHud(), "Unbreaking");
        ClientGameTestCommands.clearChat(this.context);
        this.stage(
                "enchants.blacklist",
                "/blacklistedenchants add | remove | query",
                "It starts with only the curses here. A new entry leaves the missing list",
                () -> {
                    this.type("blacklistedenchants add minecraft:unbreaking");
                    this.rest(20);
                    this.type("blacklistedenchants query");
                    this.rest(20);
                    this.type("blacklistedenchants remove minecraft:unbreaking");
                    this.expect(new EnchantInfoHud(), "Unbreaking");
                });
    }

    private void command(final String id, final String command, final String subtitle) {
        ClientGameTestCommands.clearChat(this.context);
        this.stage(id, "/" + command, subtitle, () -> this.type(command));
    }

    private void statusEffects() {
        this.arrange(
                FIGHT,
                SOUTH,
                player ->
                        give(
                                player,
                                new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                                new ItemStack(Items.MILK_BUCKET)));
        this.stage(
                "effects.off",
                "Status effects",
                "Vanilla behavior (icons without names or time left)",
                () -> {
                    this.context.getInput().holdKey(options -> options.keyUse);
                    this.context.waitFor(
                            client -> !client.player.getActiveEffects().isEmpty(), TIMEOUT_TICKS);
                    this.context.getInput().releaseKey(options -> options.keyUse);
                });
        this.stage(
                "config.effects",
                "Config editor",
                "Status Effect HUD on, Enchant Info HUD off",
                () -> this.switchTo("Status Effect HUD"));
        this.stage(
                "effects.on",
                "Status Effect HUD",
                "Icons, names, levels and time left",
                () -> {
                    this.expect(new StatusEffectHud()::getLines, "Resistance");
                    this.rest(8);
                    this.click(options -> options.keyHotbarSlots[1]);
                    this.context.getInput().holdKey(options -> options.keyUse);
                    this.context.waitFor(
                            client -> client.player.getActiveEffects().isEmpty(), TIMEOUT_TICKS);
                    this.context.getInput().releaseKey(options -> options.keyUse);
                });
    }

    private void items() {
        this.dropItems();
        this.stage(
                "items.vanilla",
                "Picking up items",
                "Vanilla behavior (no totals, and no list of what you gained)",
                this::pickItemsUp);

        this.dropItems();
        this.stage(
                "config.items",
                "Config editor",
                "Food and Projectile with slot counts, and Item Log on. Status Effect off",
                () -> {
                    this.openConfig();
                    this.show("Food HUD", "Projectile HUD", "Item Log HUD");
                    this.mouse.toggle(SLOT_COUNTS, "Food HUD");
                    this.mouse.collapse("Food HUD");
                    this.mouse.toggle(SLOT_COUNTS, "Projectile HUD");
                    this.mouse.saveConfig();
                });
        this.stage(
                "items.pickup",
                "Projectile HUD, Food HUD and Item Log HUD",
                "Totals and slots of what you carry, and a row for every item you gain or lose",
                () -> {
                    this.pickItemsUp();
                    this.expect(new ProjectileHud(), "Arrows: 80 [");
                    this.expect(new FoodHud(), "Bread: 69 [");
                    this.context.waitFor(
                            client -> ModItemLogEvents.log().size() == DROPPED_ITEMS,
                            TIMEOUT_TICKS);
                });
        this.stage(
                "items.use",
                "Projectile HUD, Food HUD and Item Log HUD",
                "Shooting, throwing and eating take items off",
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "It goes on where the last item was picked up");
                    this.context.getInput().holdKeyFor(options -> options.keyUse, 22);
                    this.context.waitTicks(4);
                    this.click(options -> options.keyHotbarSlots[2]);
                    for (int thrown = 0; thrown < 3; thrown++) {
                        this.click(options -> options.keyUse);
                    }
                    this.click(options -> options.keyHotbarSlots[6]);
                    this.context.getInput().holdKey(options -> options.keyUse);
                    this.expect(new FoodHud(), "Steak: 5");
                    this.context.getInput().releaseKey(options -> options.keyUse);
                });
    }

    private void pickItemsUp() {
        ClientGameTestStages.allowWalk(this.context, "Items are picked up by walking over them");
        this.context.getInput().holdKey(options -> options.keyUp);
        this.context.waitFor(
                client ->
                        client.player.getInventory().contains(steak -> steak.is(Items.COOKED_BEEF)),
                TIMEOUT_TICKS);
        this.context.getInput().releaseKey(options -> options.keyUp);
    }

    private void dropItems() {
        this.arrange(
                ITEMS,
                SOUTH,
                player -> {
                    give(player, new ItemStack(Items.BOW));
                    // What is picked up starts a second slot, so the elements list each slot.
                    player.getInventory()
                            .setItem(InventoryMenu.INV_SLOT_START, new ItemStack(Items.ARROW, 64));
                    player.getInventory()
                            .setItem(
                                    InventoryMenu.INV_SLOT_START + 1,
                                    new ItemStack(Items.BREAD, 64));
                    player.getFoodData().setFoodLevel(12);
                    final List<ItemStack> dropped =
                            List.of(
                                    new ItemStack(Items.ARROW, 16),
                                    new ItemStack(Items.SNOWBALL, 8),
                                    new ItemStack(Items.ENDER_PEARL, 4),
                                    new ItemStack(Items.WIND_CHARGE, 8),
                                    new ItemStack(Items.BREAD, 5),
                                    new ItemStack(Items.COOKED_BEEF, 6));
                    for (int index = 0; index < dropped.size(); index++) {
                        player.level()
                                .addFreshEntity(
                                        new ItemEntity(
                                                player.level(),
                                                ITEMS.x,
                                                ITEMS.y,
                                                ITEMS.z + 2.5D + index,
                                                dropped.get(index),
                                                0.0D,
                                                0.0D,
                                                0.0D));
                    }
                });
    }

    private void fishing() {
        this.arrange(PUDDLE, SOUTH, player -> give(player, new ItemStack(Items.FISHING_ROD)));
        this.stage(
                "config.fishing",
                "Config editor",
                "Fishing HUD on, Food, Projectile and Item Log off",
                () -> this.switchTo("Fishing HUD"));
        this.cast(
                "fishing.shallow",
                "Shallow water is not open water, so there is no treasure",
                "Open water: no");

        this.arrange(LAKE, SOUTH, player -> give(player, new ItemStack(Items.FISHING_ROD)));
        this.cast("fishing.open", "Open water, so treasure can be caught", "Open water: yes");
    }

    private void cast(final String id, final String subtitle, final String expected) {
        this.stage(
                id,
                "Fishing HUD",
                subtitle,
                () -> {
                    this.click(options -> options.keyUse);
                    this.expect(new FishingHud(), expected);
                    this.rest(READING_TICKS);
                    this.click(options -> options.keyUse);
                });
    }

    private void waypoints() {
        this.arrange(CAMP, NORTH, player -> {});
        this.stage(
                "waypoints.world_centre",
                "Manage Waypoints",
                "U opens the list. Show brings the built-in World Center back",
                () -> {
                    this.openWaypoints();
                    this.clickWaypoint(0);
                    this.mouse.clickButton("Show");
                    this.rest(6);
                    this.mouse.clickButton("Done");
                });
        this.stage(
                "waypoints.create",
                "Waypoints",
                "B creates one where you stand. World Center is always there",
                () -> {
                    ClientGameTestStages.allowWalk(
                            this.context, "The waypoint is made where the player stands");
                    this.click(options -> key("key.brainagehud.createWaypoint"));
                    this.requireWaypoints("Waypoint 1");
                    this.rest(4);
                    this.context.getInput().holdKey(options -> options.keyDown);
                    this.context.waitTicks(50);
                    this.context.getInput().releaseKey(options -> options.keyDown);
                    this.rest(10);
                });
        this.stage(
                "waypoints.command",
                "/waypoints add <name> [<x> <y> <z>]",
                "Far waypoints show their distance, and their name when you look at them",
                () -> {
                    ClientGameTestStages.allowClosingTurn(
                            this.context,
                            "the name of a far waypoint",
                            "It only shows when the player looks at the waypoint");
                    ClientGameTestStages.allowTurn(
                            this.context, "The name only shows when the player looks at it");
                    ClientGameTestStages.allowNewStart(
                            this.context, "The first waypoint is in view from here");
                    this.type("waypoints add \"Far Base\" -16 -60 125");
                    this.requireWaypoints("Waypoint 1", "Far Base");
                    this.rest(10);
                    this.turnTo(new Vec3(-15.5D, GROUND + 2.0D, 125.5D), TURN_TICKS);
                    this.rest(4);
                });
        ClientGameTestCommands.clearChat(this.context);
        this.stage(
                "waypoints.manage",
                "Manage Waypoints",
                "U opens the list, to add, edit, hide, show and delete waypoints",
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The far waypoint is in view from here");
                    this.openWaypoints();
                    this.clickWaypoint(1);
                    this.mouse.clickButton("Edit");
                    this.context.waitForScreen(WaypointEditScreen.class);
                    this.rest(8);
                    ClientGameTestStages.hold(() -> this.erase("Waypoint 1".length()));
                    ClientGameTestTyping.type(this.context, "Camp");
                    this.rest(10);
                    this.mouse.clickButton("Save");
                    this.context.waitForScreen(WaypointsScreen.class);
                    this.requireWaypoints("Camp", "Far Base");
                    this.clickWaypoint(1);
                    this.mouse.clickButton("Hide");
                    this.rest(10);
                    this.mouse.clickButton("Show");
                    this.mouse.clickButton("Done");
                    this.rest(6);
                });
        this.stage(
                "waypoints.chat",
                "Chat feedback",
                "Confirmations are green, and mistakes are red",
                () -> {
                    this.type("waypoints list");
                    this.rest(16);
                    this.type("waypoints remove \"Far Base\"");
                    this.requireWaypoints("Camp");
                    this.rest(12);
                    this.type("waypoints add Base 1 two 3");
                    this.rest(4);
                });
        ClientGameTestCommands.clearChat(this.context);
        this.stage(
                "waypoints.delete",
                "The Delete key",
                "It deletes the selected waypoint. World Center stays, and can be hidden",
                () -> {
                    this.openWaypoints();
                    this.clickWaypoint(1);
                    this.rest(6);
                    this.click(InputConstants.KEY_DELETE);
                    this.requireWaypoints();
                    this.rest(16);
                    this.clickWaypoint(0);
                    this.rest(6);
                    this.click(InputConstants.KEY_DELETE);
                    this.rest(16);
                    this.mouse.clickButton("Hide");
                    this.rest(6);
                    this.click(InputConstants.KEY_ESCAPE);
                });
    }

    private void inventoryStats() {
        this.arrange(
                CAMP,
                NORTH,
                player ->
                        give(
                                player,
                                enchantedPickaxe(player),
                                new ItemStack(Items.TORCH, 48),
                                new ItemStack(Items.BREAD, 12)));
        this.stage(
                "inventory.key",
                "The game's Key Binds screen",
                "Inventory Stats has no key by default. Here it gets I",
                () -> {
                    this.openControls();
                    this.mouse.clickWidget("Key Binds...");
                    this.context.waitForScreen(KeyBindsScreen.class);
                    this.mouse.clickKeyBind(key("key.brainagehud.inventoryStats"));
                    this.rest(6);
                    this.click(InputConstants.KEY_I);
                    this.rest(6);
                    this.mouse.clickWidget("Done");
                    this.context.waitForScreen(ControlsScreen.class);
                    this.closeControls();
                });
        this.stage(
                "inventory.stats",
                "Inventory Stats key",
                "Lists every filled slot in chat with its count, item and enchantments",
                () -> this.click(options -> key("key.brainagehud.inventoryStats")));
    }

    private void fullbright() {
        this.arrange(CAVE, SOUTH, player -> give(player, new ItemStack(Items.IRON_PICKAXE)));
        this.stage(
                "fullbright.off",
                "Fullbright",
                "Vanilla behavior (a cave without torches is dark)",
                () -> {
                    this.click(options -> options.keyAttack);
                    this.rest(16);
                    this.click(options -> options.keyAttack);
                });
        this.stage(
                "fullbright.on",
                "/fullbright <amount>",
                "The lowest amount makes it black, and the highest lights everything",
                () -> {
                    this.type("fullbright -1");
                    this.rest(16);
                    this.type("fullbright 1");
                    this.rest(READING_TICKS);
                    this.type("fullbright 0");
                });
    }

    private void editor() {
        this.arrange(WALK, EAST, player -> {});
        this.stage(
                "editor",
                "HUD element editor",
                "Numpad Plus: drag a stack, or use the arrow keys",
                () -> {
                    this.context.getInput().pressKey(ModKeys.OPEN_ELEMENT_EDITOR);
                    this.context.waitForScreen(HudElementEditor.class);
                    this.settleCursor();
                    final Vec2 centre =
                            this.centre(ConfigUtils.getConfig().positionHudConfig.coreSettings);
                    this.mouse.drag(centre, new Vec2(centre.x + 90.0F, centre.y + 110.0F));
                    for (int nudge = 0; nudge < 3; nudge++) {
                        this.click(InputConstants.KEY_DOWN);
                    }
                    this.rest(6);
                    this.mouse.pointAtButton("Help");
                    this.rest(30);
                    this.mouse.clickButton("Save & Close");
                });
        this.stage(
                "editor.link",
                "HUD element editor",
                "Drag an element out of its stack, or drop it beside another to link it",
                () -> {
                    this.context.getInput().pressKey(ModKeys.OPEN_ELEMENT_EDITOR);
                    this.context.waitForScreen(HudElementEditor.class);
                    this.settleCursor();
                    final CoreSettings network =
                            ConfigUtils.getConfig().networkHudConfig.coreSettings;
                    final Vec2 linked = this.centre(network);
                    final Vec2 away = new Vec2(200.0F, 40.0F);
                    this.mouse.drag(linked, linked.add(away));
                    this.requireLink(network, false);
                    this.rest(16);
                    // Out of its stack the element is only as wide as its own text.
                    final Vec2 apart = this.centre(network);
                    this.mouse.drag(apart, apart.add(away.negated()));
                    this.requireLink(network, true);
                    this.rest(16);
                    this.mouse.clickButton("Save & Close");
                });
    }

    private void armourStyle() {
        this.arrange(FIGHT, SOUTH, BrainageHudShowcase::wearArmour);
        this.stage(
                "armour.size",
                "Armor Info HUD",
                "Style Overrides sets the size of the numbers",
                () -> {
                    this.openConfig();
                    this.mouse.slide(
                            "Size",
                            1.0F,
                            "Armor Info HUD",
                            CORE_SETTINGS,
                            STYLE_OVERRIDES,
                            LINES,
                            "Numbers");
                    this.mouse.saveConfig();
                });
        this.stage(
                "armour.names",
                "Armor Info HUD",
                "Show Item Names lists each item with its name",
                () -> {
                    this.openConfig();
                    this.mouse.toggle("Show Item Names", "Armor Info HUD");
                    this.mouse.saveConfig();
                });
    }

    private static void wearArmour(final ServerPlayer player) {
        give(player, new ItemStack(Items.DIAMOND_SWORD));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
    }

    private void gameHud() {
        this.arrange(WALK, EAST, player -> {});
        this.server.runOnServer(BrainageHudShowcase::prepareGameHud);
        this.stage(
                "config.position_again",
                "Config editor",
                "Position, Network and Entity on, always with the rotation. Fishing off",
                () -> {
                    this.openConfig();
                    this.show("Position HUD", "Network HUD", "Entity HUD");
                    this.mouse.toggle(FARMING_TOOL, "Position HUD");
                    this.mouse.saveConfig();
                });
        this.avoidVanillaHud("off");
        this.stage(
                "game_hud.off",
                "Avoid Vanilla HUD off",
                "The server's boss bar and scoreboard cover elements",
                this::showGameHud);
        this.server.runOnServer(
                minecraftServer -> {
                    run(minecraftServer, HIDE_BOSS_BAR);
                    run(minecraftServer, HIDE_SCOREBOARD);
                });
        ClientGameTestCommands.clearChat(this.context);
        this.avoidVanillaHud("on");
        this.stage(
                "game_hud.on",
                "Avoid Vanilla HUD on (default)",
                "Elements move out of the way of both",
                () -> {
                    this.showGameHud();
                    this.context.waitFor(client -> hasMadeRoom(), TIMEOUT_TICKS);
                });
        this.stage(
                "game_hud.gone",
                "Avoid Vanilla HUD on (default)",
                "They move back to their places afterwards",
                () -> {
                    this.type(HIDE_BOSS_BAR);
                    this.type(HIDE_SCOREBOARD);
                    this.context.waitFor(client -> !hasMadeRoom(), TIMEOUT_TICKS);
                });
        ClientGameTestCommands.clearChat(this.context);
        // the elements go up to the corner, and the captions below them
        this.lowerKeystrokes(-CAPTIONS_HEIGHT - BELOW_CAPTIONS);
        ClientGameTestRecorder.keepCaptionBelow(this.context, BELOW_KEYSTROKES);
        this.stage(
                "game_hud.effects",
                "Avoid Vanilla HUD on (default)",
                "Elements also move below the game's effect icons when the Status Effect HUD is off",
                () -> {
                    this.type("effect give @s haste infinite");
                    this.context.waitFor(client -> hasMadeRoom(), TIMEOUT_TICKS);
                    this.rest(16);
                    this.type("effect clear @s");
                    this.context.waitFor(client -> !hasMadeRoom(), TIMEOUT_TICKS);
                });
        ClientGameTestRecorder.keepCaptionBelow(this.context, 0);
        this.lowerKeystrokes(CAPTIONS_HEIGHT + BELOW_CAPTIONS);
        ClientGameTestCommands.clearChat(this.context);
    }

    private void avoidVanillaHud(final String state) {
        this.stage(
                "config.avoid." + state,
                LIBRARY_EDITOR,
                "Avoid Vanilla HUD " + state,
                () -> {
                    this.mouse.openConfig(key("key.hudrendererlib.openConfig"));
                    this.mouse.toggle("Avoid Vanilla HUD");
                    this.mouse.saveConfig();
                });
    }

    private void showGameHud() {
        this.type("bossbar set film:dragon players @a");
        this.type("scoreboard objectives setdisplay sidebar kills");
    }

    /** Both exist, but nobody sees them yet. */
    private static void prepareGameHud(final MinecraftServer server) {
        run(server, "bossbar add film:dragon \"Ender Dragon\"");
        run(server, "bossbar set film:dragon color pink");
        run(server, "bossbar set film:dragon value 80");
        run(server, "scoreboard objectives add kills dummy \"Kills\"");
        for (int player = 0; player < SCORES; player++) {
            run(
                    server,
                    "scoreboard players set Player_%c kills %d"
                            .formatted((char) ('A' + player), SCORES - player));
        }
    }

    /** The settings that every element follows, and the ones of a single line. */
    private void styles() {
        this.arrange(WALK, EAST, player -> give(player, new ItemStack(Items.ARROW, 64)));
        this.stage(
                "style.line",
                "Settings of one line",
                "Projectile on, Network and Entity off. Show Name brings back the name of the light line",
                () -> {
                    this.openConfig();
                    this.show("Position HUD", "Projectile HUD");
                    this.mouse.toggle(
                            "Show Name",
                            "Position HUD",
                            CORE_SETTINGS,
                            STYLE_OVERRIDES,
                            LINES,
                            "Light");
                    this.mouse.saveConfig();
                    this.expect(new PositionHud(), "Light: ");
                });
        for (final EnumTextAlignment alignment :
                List.of(
                        EnumTextAlignment.CENTER,
                        EnumTextAlignment.LEFT,
                        EnumTextAlignment.RIGHT,
                        EnumTextAlignment.AUTOMATIC)) {
            this.stage(
                    "style.alignment." + alignment.name().toLowerCase(Locale.ROOT),
                    LIBRARY_EDITOR,
                    TEXT_ALIGNMENT + ": " + alignment,
                    () -> {
                        this.chooseForAll(TEXT_ALIGNMENT, alignment.toString());
                        this.context.waitFor(
                                client -> libraryConfig().textAlignment == alignment,
                                TIMEOUT_TICKS);
                    });
        }
        this.stage(
                "style.spacing.own",
                "Style Overrides",
                "Number Spacing of the Position HUD: Global",
                () -> {
                    this.openConfig();
                    this.mouse.choose(
                            NUMBER_SPACING_SETTING,
                            EnumNumberSpacingOverride.GLOBAL.toString(),
                            "Position HUD",
                            CORE_SETTINGS,
                            STYLE_OVERRIDES);
                    this.mouse.saveConfig();
                });
        this.stage(
                "style.spacing",
                NUMBER_SPACING_SETTING + ": " + EnumNumberSpacing.FILL,
                "Leading zeros keep the numbers as long as they can get",
                () -> {
                    ClientGameTestStages.allowWalk(
                            this.context, "The zeros show while the numbers change");
                    this.chooseForAll(NUMBER_SPACING_SETTING, EnumNumberSpacing.FILL.toString());
                    this.context.getInput().holdKey(options -> options.keyUp);
                    this.waitForX(WALK.x + 6.0D);
                    this.context.getInput().releaseKey(options -> options.keyUp);
                });
        this.context.runOnClient(
                client -> {
                    libraryConfig().numberSpacing = EnumNumberSpacing.OFF;
                    io.github.brainage04.hudrendererlib.util.ConfigUtils.saveConfigClasses();
                });
    }

    private void chooseForAll(final String setting, final String value) {
        this.mouse.openConfig(key("key.hudrendererlib.openConfig"));
        this.mouse.choose(setting, value);
        this.mouse.saveConfig();
    }

    private static HudRendererLibConfig libraryConfig() {
        return io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig();
    }

    private void arrange(final Vec3 stand, final float yaw, final Consumer<ServerPlayer> equip) {
        this.newPlace = PLACES.get(stand);
        this.loadWholeArea();
        this.server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final List<Entity> leftovers = new ArrayList<>();
                    player.level().getAllEntities().forEach(leftovers::add);
                    leftovers.remove(player);
                    leftovers.forEach(Entity::discard);
                    player.getInventory().clearContent();
                    player.getAbilities().invulnerable = false;
                    player.removeAllEffects();
                    player.setHealth(player.getMaxHealth());
                    player.getFoodData().setFoodLevel(20);
                    player.teleportTo(
                            player.level(), stand.x, stand.y, stand.z, Set.of(), yaw, PITCH, true);
                    equip.accept(player);
                });
        this.context.waitFor(
                client ->
                        client.level.dimension() == Level.OVERWORLD
                                && client.player.position().distanceTo(stand) < 0.01D,
                LOAD_TIMEOUT_TICKS);
        this.context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
        ClientGameTestCommands.clearChat(this.context);
        this.buildWholeView(yaw);
    }

    /** The client builds only what the camera sees, so it looks all around before a scene. */
    private void buildWholeView(final float yaw) {
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            this.look(side.toYRot(), 0.0F);
            ClientGameTestWaits.waitForWholeView(
                    this.context, LOOKED_AROUND_TICKS, LOAD_TIMEOUT_TICKS);
        }
        this.look(yaw, PITCH);
        ClientGameTestWaits.waitForWholeView(this.context, SETTLED_TICKS, LOAD_TIMEOUT_TICKS);
    }

    private void look(final float yaw, final float pitch) {
        this.context.runOnClient(
                client -> {
                    client.player.setYRot(yaw);
                    client.player.setXRot(pitch);
                });
        this.context.waitTick();
    }

    /** Every element starts off. */
    private static void configure() {
        for (final ICoreHudElement<? extends ICoreSettingsContainer> element :
                HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            settings.enabled = false;
        }

        ConfigUtils.saveConfig();
    }

    private static void load(final ServerLevel level, final ChunkPos first, final ChunkPos last) {
        ChunkPos.rangeClosed(first, last)
                .forEach(
                        chunk -> {
                            level.getChunk(chunk.x(), chunk.z(), ChunkStatus.FULL, true);
                            level.setChunkForced(chunk.x(), chunk.z(), true);
                        });
    }

    /** Around it the world stays air. */
    private static void generateGround(final ServerLevel level) {
        ChunkPos.rangeClosed(GROUND_CENTRE, GROUND_RADIUS)
                .filter(
                        chunk ->
                                chunk.distanceSquared(GROUND_CENTRE)
                                        <= GROUND_RADIUS * GROUND_RADIUS)
                .forEach(chunk -> level.getChunk(chunk.x(), chunk.z(), ChunkStatus.FULL, true));
        ((FlatLevelSource) level.getChunkSource().getGenerator()).settings().getLayers().clear();
    }

    private static void buildScenery(final MinecraftServer server) {
        // Autosave every 6000 ticks (26.3 MinecraftServer.java:204) slows the server in a scene.
        run(server, "save-off");
        // they would come up in the chat of a scene that is about something else
        run(server, "gamerule show_advancement_messages false");
        final ServerLevel level = server.overworld();
        generateGround(level);
        if (!level.getBlockState(new BlockPos(0, GROUND - 1, 0)).is(Blocks.GRASS_BLOCK)) {
            throw new AssertionError("The flat world's grass does not end at y " + GROUND);
        }
        load(level, new ChunkPos(-2, -2), new ChunkPos(5, 10));
        load(level, new ChunkPos(-4, 2), new ChunkPos(-3, 4));
        try (InputStream scenery =
                Objects.requireNonNull(
                        BrainageHudShowcase.class.getResourceAsStream(SCENERY), SCENERY)) {
            new String(scenery.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .forEach(command -> run(server, command));
        } catch (final IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    /** Every fault of a run is reported together, because a run takes long. */
    private void collectFault(final String id, final Runnable step) {
        try {
            step.run();
        } catch (final AssertionError fault) {
            BrainageHUD.LOGGER.error("Film fault in {}", id, fault);
            this.faults.add(id + ": " + fault.getMessage());
        }
    }

    private void stage(
            final String id, final String title, final String subtitle, final Runnable action) {
        ClientGameTestStages.markStage(id);
        if (this.newPlace != null) {
            ClientGameTestStages.allowNewStart(this.context, this.newPlace);
            this.newPlace = null;
        }
        ClientGameTestRecorder.showStep(this.context, id, title, subtitle);
        this.collectFault(id, action);
        this.collectFault(id, () -> ClientGameTestStages.endStage(this.context, id));
    }

    /** The picture may stand still while the viewer reads it. */
    private void rest(final int ticks) {
        ClientGameTestStages.hold(this.context, ticks);
    }

    private Vec3 ahead(final float pitch, final float yaw) {
        return this.context.computeOnClient(
                client ->
                        client.player
                                .getEyePosition()
                                .add(Vec3.directionFromRotation(pitch, yaw).scale(GLANCE_REACH)));
    }

    /**
     * The recorder logs the cursor from its first move on, and a glide would seem to start fast.
     */
    private void settleCursor() {
        final Vec2 at =
                this.context.computeOnClient(
                        client ->
                                new Vec2(
                                        client.gui.screen().width / 2.0F + 1.0F,
                                        client.gui.screen().height / 2.0F));
        ClientGameTestMouse.glideTo(this.context, at);
        this.rest(4);
    }

    private void openConfig() {
        this.mouse.openConfig(key("key.brainagehud.openConfig"));
    }

    private void switchTo(final String... elements) {
        this.openConfig();
        this.show(elements);
        this.mouse.saveConfig();
    }

    /** Date/Time, Keystrokes and Subtitles stay on beside these. */
    private void show(final String... elements) {
        final Set<String> wanted = new HashSet<>(List.of(elements));
        wanted.add("Date/Time HUD");
        wanted.add(KEYSTROKES);
        wanted.add("Subtitles HUD");
        final List<String> changed =
                this.context.computeOnClient(
                        client ->
                                HudRenderer.REGISTERED_ELEMENTS.stream()
                                        .map(
                                                element ->
                                                        element.getElementConfig()
                                                                .getCoreSettings())
                                        .filter(
                                                settings ->
                                                        settings.enabled
                                                                != wanted.contains(
                                                                        settings.elementName))
                                        .map(settings -> settings.elementName)
                                        .sorted()
                                        .toList());
        for (final String element : changed) {
            this.mouse.toggle(ENABLED, element, CORE_SETTINGS);
            this.mouse.collapse(element);
        }
    }

    private void hideChunkBorders() {
        this.context.runOnClient(
                client -> {
                    if (client.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_BORDERS)) {
                        client.debugEntries.toggleStatus(DebugScreenEntries.CHUNK_BORDERS);
                    }
                });
    }

    private void click(final Function<Options, KeyMapping> key) {
        ClientGameTestPlayerActions.click(this.context, key);
    }

    private void press(final Function<Options, KeyMapping> key) {
        this.context.getInput().holdKeyFor(key, HELD_TICKS);
        this.context.waitTicks(ClientGameTestPlayerActions.RELEASED_GAP_TICKS);
    }

    private void click(final int key) {
        this.context.getInput().holdKeyFor(key, ClientGameTestPlayerActions.VISIBLE_PRESS_TICKS);
        this.context.waitTicks(ClientGameTestPlayerActions.RELEASED_GAP_TICKS);
    }

    private void erase(final int letters) {
        for (int erased = 0; erased < letters; erased += 2) {
            this.context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
            this.context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
            this.context.waitTick();
        }
    }

    private void type(final String command) {
        ClientGameTestStages.hold(() -> ClientGameTestCommands.typeCommand(this.context, command));
        this.context.waitTicks(2);
    }

    private void turnTo(final Vec3 point, final int ticks) {
        ClientGameTestPlayerActions.turnTowards(this.context, point, ticks);
    }

    private void waitForX(final double x) {
        this.context.waitFor(client -> client.player.getX() >= x, TIMEOUT_TICKS);
    }

    private void pressChunkBorders() {
        this.context.getInput().holdKey(options -> options.keyDebugModifier);
        this.context.getInput().pressKey(options -> options.keyDebugShowChunkBorders);
        this.context.getInput().releaseKey(options -> options.keyDebugModifier);
        this.context.waitTicks(4);
    }

    /** Uses the held spawn egg on a point, and keeps what it spawns in view. */
    private void spawn(final EntityType<? extends Mob> type, final Vec3 at) {
        this.turnTo(at, SHORT_TURN_TICKS);
        // A mob that walks through the crosshair takes the click.
        for (int use = 0; use < MOST_AIMS && !this.lives(type); use++) {
            this.click(options -> options.keyUse);
            this.context.waitTicks(SPAWN_TICKS);
        }
        if (!this.lives(type)) {
            throw new AssertionError("The spawn egg did not spawn a " + type);
        }
    }

    private boolean lives(final EntityType<? extends Mob> type) {
        return this.context.computeOnClient(client -> living(client, type) != null);
    }

    private static Mob living(final Minecraft client, final EntityType<? extends Mob> type) {
        for (final Entity entity : client.level.entitiesForRendering()) {
            if (entity.getType() == type && ((Mob) entity).getHealth() > 0.0F) {
                return (Mob) entity;
            }
        }
        return null;
    }

    private void hitHusk() {
        this.context.waitFor(
                client -> living(client, EntityTypes.HUSK).distanceTo(client.player) < SWORD_REACH,
                TIMEOUT_TICKS);
        this.aimAt(EntityTypes.HUSK, SWORD_REACH);
        this.context.waitFor(
                client -> aimedAt(client, EntityTypes.HUSK, SWORD_REACH), TIMEOUT_TICKS);
        ClientGameTestPlayerActions.requireLookingAtEntity(
                this.context,
                this.context.computeOnClient(client -> living(client, EntityTypes.HUSK).getId()));
        this.click(options -> options.keyAttack);
    }

    private void aimAt(final EntityType<? extends Mob> type, final double reach) {
        for (int turn = 0;
                turn < MOST_AIMS
                        && !this.context.computeOnClient(client -> aimedAt(client, type, reach));
                turn++) {
            final Vec3 middle =
                    this.context.computeOnClient(
                            client -> living(client, type).getBoundingBox().getCenter());
            this.turnTo(middle, AIM_TICKS);
        }
    }

    private static boolean aimedAt(
            final Minecraft client, final EntityType<? extends Mob> type, final double reach) {
        return client.hitResult instanceof final EntityHitResult hit
                && hit.getEntity().getType() == type
                && hit.getLocation().distanceTo(client.player.getEyePosition()) < reach;
    }

    private void openWaypoints() {
        this.context.getInput().pressKey(key("key.brainagehud.manageWaypoints"));
        this.context.waitForScreen(WaypointsScreen.class);
        this.settleCursor();
    }

    private void clickWaypoint(final int row) {
        final int middle =
                this.context.computeOnClient(client -> client.getWindow().getGuiScaledWidth() / 2);
        this.mouse.click(new Vec2(middle, WAYPOINT_LIST_TOP + WAYPOINT_ROW_HEIGHT * (row + 0.5F)));
    }

    private void requireWaypoints(final String... names) {
        final List<String> found =
                this.context.computeOnClient(
                        client ->
                                WaypointStore.current().orElseThrow().stream()
                                        .map((final Waypoint waypoint) -> waypoint.name)
                                        .toList());
        if (!found.equals(List.of(names))) {
            throw new AssertionError(
                    "Expected the waypoints " + List.of(names) + ", found " + found);
        }
    }

    private Vec2 menuSlot(final int index) {
        return this.context.computeOnClient(
                client -> {
                    final InventoryScreen screen = (InventoryScreen) client.gui.screen();
                    final Slot slot = screen.getMenu().slots.get(index);
                    return new Vec2(
                            (screen.width - INVENTORY_WIDTH) / 2.0F + slot.x + SLOT_CENTRE,
                            (screen.height - INVENTORY_HEIGHT) / 2.0F + slot.y + SLOT_CENTRE);
                });
    }

    private Vec2 centre(final CoreSettings settings) {
        return this.context.computeOnClient(
                client -> {
                    final ElementCorners corners =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    return new Vec2(
                            (corners.left + corners.right) / 2.0F,
                            (corners.top + corners.bottom) / 2.0F);
                });
    }

    private void requireLink(final CoreSettings settings, final boolean isLinked) {
        final EnumLinkSide side = this.context.computeOnClient(client -> settings.link.side);
        if (side != EnumLinkSide.NONE != isLinked) {
            throw new AssertionError(
                    "%s must be %s, but its link is %s"
                            .formatted(settings.elementName, isLinked ? "linked" : "apart", side));
        }
    }

    private void expect(final IBasicCoreHudElement<?> element, final String text) {
        this.expect(element::getLines, text);
    }

    private void expect(final Supplier<TextList> lines, final String text) {
        this.context.waitFor(
                client -> lines.get().stream().anyMatch(line -> words(line).contains(text)),
                TIMEOUT_TICKS);
    }

    /** The line without the spacing that keeps its numbers in fixed columns. */
    private static String words(final Component line) {
        return line.getString().replaceAll(NUMBER_SPACING, "");
    }

    private static KeyMapping key(final String name) {
        final KeyMapping key = KeyMapping.get(name);
        if (key == null) {
            throw new AssertionError("There is no key " + name);
        }
        return key;
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void run(final MinecraftServer server, final String command) {
        final CommandSourceStack source =
                server.createCommandSourceStack()
                        .withPermission(PermissionSet.ALL_PERMISSIONS)
                        .withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, command);
    }

    private static void give(final ServerPlayer player, final ItemStack... hotbar) {
        for (int slot = 0; slot < hotbar.length; slot++) {
            player.getInventory().setItem(slot, hotbar[slot]);
        }
    }

    private static ItemStack nearlyBroken(final Item item) {
        final ItemStack stack = new ItemStack(item);
        stack.setDamageValue(stack.getMaxDamage() - 1);
        return stack;
    }

    private static ItemStack enchantedPickaxe(final ServerPlayer player) {
        final ItemStack pickaxe =
                enchanted(player, Items.DIAMOND_PICKAXE, Enchantments.EFFICIENCY, 3);
        enchant(player, pickaxe, Enchantments.UNBREAKING, 3);
        enchant(player, pickaxe, Enchantments.MENDING, 1);
        return pickaxe;
    }

    private static ItemStack enchanted(
            final ServerPlayer player,
            final Item item,
            final ResourceKey<Enchantment> enchantment,
            final int level) {
        final ItemStack stack = new ItemStack(item);
        enchant(player, stack, enchantment, level);
        return stack;
    }

    private static void enchant(
            final ServerPlayer player,
            final ItemStack stack,
            final ResourceKey<Enchantment> enchantment,
            final int level) {
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        stack.enchant(enchantments.getOrThrow(enchantment), level);
    }
}
