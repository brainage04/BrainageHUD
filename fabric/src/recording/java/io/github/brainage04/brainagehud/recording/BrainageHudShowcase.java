package io.github.brainage04.brainagehud.recording;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.ArmourInfoHudConfig;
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
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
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
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.SharedConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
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
    private static final int GROUND = -60;
    private static final int GUI_SCALE = 2;
    private static final int FILM_WIDTH = 1920;
    private static final int FILM_HEIGHT = 1080;

    /** The ground ends here, in chunks, so that every scene has all of it in view. */
    private static final int GROUND_RADIUS = 15;

    private static final ChunkPos GROUND_CENTRE = new ChunkPos(0, 4);
    private static final int RENDER_DISTANCE = 22;

    /** What the server sends, so that moving between two scenes brings nothing new into view. */
    private static final int LOADED_DISTANCE = 32;

    /** How far the elements at the top move down, to clear the film's stopwatch and captions. */
    private static final int STOPWATCH_HEIGHT = 35;

    private static final int CAPTIONS_HEIGHT = 150;

    private static final String NUMBER_SPACING = "[\u2000-\u2008]";

    /** The height of the game's effect icons, which the caption makes room for. */
    private static final int EFFECT_ICONS_HEIGHT = 26;

    /** How far the caption moves down in the scene that opens the game's debug text. */
    private static final int DEBUG_TEXT_CAPTION_TOP = 104;

    private static final Identifier CAPTION =
            Identifier.fromNamespaceAndPath(
                    "minecraftmodconventions", "gametest_recording_feedback");

    private static final float NORTH = 180.0F;
    private static final float SOUTH = 0.0F;
    private static final float EAST = -90.0F;

    private static final Vec3 WALK = new Vec3(2.5D, GROUND, 0.5D);
    private static final Vec3 MOBS = new Vec3(2.5D, GROUND, 48.5D);
    private static final Vec3 FIGHT = new Vec3(2.5D, GROUND, 64.5D);
    private static final Vec3 ITEMS = new Vec3(2.5D, GROUND, 80.5D);
    private static final Vec3 LAKE = new Vec3(2.5D, GROUND, 112.5D);
    private static final Vec3 PUDDLE = new Vec3(34.5D, GROUND, 112.5D);
    private static final Vec3 CAMP = new Vec3(9.5D, GROUND, 146.5D);

    /** Inside a hill behind the other scenes, and within their render distance. */
    private static final Vec3 CAVE = new Vec3(-47.5D, GROUND, 46.5D);

    private static final double DOOR_X = 33.0D;
    private static final double HUT_X = 37.0D;

    private static final int TURN_TICKS = 13;
    private static final float GLANCE_DEGREES = 10.0F;
    private static final double GLANCE_REACH = 10.0D;
    private static final int SHORT_TURN_TICKS = 9;
    private static final int AIM_TICKS = 6;
    private static final int MOST_AIMS = 4;
    private static final int SPAWN_TICKS = 3;
    private static final int SETTLED_TICKS = 15;
    private static final int LOOKED_AROUND_TICKS = 5;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int TIMEOUT_TICKS = 200;
    private static final int TYPED_TICKS = 10;

    private static final int SLOW_TICK_RATE = 12;
    private static final String TPS = "TPS: ";
    private static final double SWORD_REACH = 2.8D;
    private static final double HUSK_START = 7.0D;

    private static final int INVENTORY_WIDTH = 176;
    private static final int INVENTORY_HEIGHT = 166;
    private static final int SLOT_CENTRE = 8;
    private static final int FIRST_HOTBAR_MENU_SLOT = 36;
    private static final int HELMET_MENU_SLOT = 5;
    private static final int FIRST_BACKPACK_SLOT = 9;
    private static final int DROPPED_ITEMS = 7;

    private static final int WAYPOINT_LIST_TOP = 32;
    private static final int WAYPOINT_ROW_HEIGHT = 24;

    private static final String ENABLED = "Enabled";
    private static final String CORE_SETTINGS = "Core Settings";
    private static final String STYLE_OVERRIDES = "Style Overrides";
    private static final String LINES = "Lines";
    private static final String TEXT_ALIGNMENT = "Text Alignment";
    private static final String NUMBER_SPACING_SETTING = "Number Spacing";

    private static final int SCORES = 15;

    private static int captionTop;
    private static int drawnFrames;

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final List<String> faults = new ArrayList<>();
    private final ScreenMouse mouse;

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
                                InputOverlay.setEnabled(false);
                                HudElementRegistry.replaceElement(
                                        CAPTION,
                                        caption ->
                                                (graphics, deltaTracker) -> {
                                                    drawnFrames++;
                                                    graphics.pose().pushMatrix();
                                                    graphics.pose().translate(0.0F, captionTop);
                                                    caption.extractRenderState(
                                                            graphics, deltaTracker);
                                                    graphics.pose().popMatrix();
                                                });
                                configure();
                            });
                },
                server -> new BrainageHudShowcase(context, server).film());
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

        this.position();
        this.mobs();
        this.performance();
        this.armourAndEnchantments();
        this.enchantmentCommands();
        this.statusEffects();
        this.items();
        this.fishing();
        this.waypoints();
        this.inventoryStats();
        this.fullbright();
        this.gameHud();
        this.editor();
        this.styles();
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    "%d film faults:%n%s"
                            .formatted(this.faults.size(), String.join("\n", this.faults)));
        }
    }

    private void position() {
        this.arrange(WALK, EAST, player -> {});
        this.showOnly();
        captionTop = DEBUG_TEXT_CAPTION_TOP;
        this.stage(
                "position.vanilla",
                "Position and direction",
                "Vanilla behavior (the debug screen shows them among other text)",
                () -> {
                    this.click(options -> options.keyDebugModifier);
                    this.glance();
                });
        this.click(options -> options.keyDebugModifier);
        captionTop = 0;
        this.stage(
                "config.always",
                "Numpad Minus: config editor",
                "Date/Time HUD and Keystrokes HUD on",
                () -> this.switchElements("Date/Time HUD", "Keystrokes HUD"));

        this.stage(
                "config.position",
                "Config editor",
                "Position, Motion and Toggle Sprint on",
                () -> this.switchElements("Motion HUD", "Position HUD", "Toggle Sprint HUD"));

        this.stage(
                "position.look",
                "Position HUD",
                "Direction and rotation follow the view. The bracket is the yaw the game stores",
                () -> {
                    for (final Vec3 side :
                            List.of(
                                    new Vec3(0.0D, 4.0D, 9.0D),
                                    new Vec3(-9.0D, -4.0D, 0.0D),
                                    new Vec3(0.0D, 2.0D, -9.0D),
                                    new Vec3(9.0D, 0.0D, 0.0D))) {
                        this.turnTo(WALK.add(side).add(0.0D, 1.62D, 0.0D), TURN_TICKS);
                        this.rest(2);
                    }
                    this.expect(new PositionHud(), "[270");
                });

        this.stage(
                "position.walk",
                "Position, Motion and Toggle Sprint HUD",
                "Speed, light, biome and movement state while you sneak, walk, sprint and jump",
                () -> {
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
                });
        this.hideChunkBorders();
        this.context.runOnClient(
                client -> {
                    client.options.toggleSprint().set(true);
                    client.options.toggleCrouch().set(true);
                });

        this.showInternalSprintValues(true);
        this.arrange(WALK, EAST, player -> {});
        this.stage(
                "sprint.toggled",
                "Toggle Sprint HUD",
                "With sprint and sneak set to toggle, one press keeps them on",
                () -> {
                    this.click(options -> options.keySprint);
                    this.context.getInput().holdKey(options -> options.keyUp);
                    this.context.waitTicks(20);
                    this.expect(new ToggleSprintHud(), "[Sprinting (Toggled)]");
                    this.context.getInput().releaseKey(options -> options.keyUp);
                    this.context.waitTicks(6);
                    this.click(options -> options.keyShift);
                    this.expect(new ToggleSprintHud(), "[Sneaking (Toggled)]");
                });
        this.click(options -> options.keyShift);
        this.click(options -> options.keySprint);
        this.context.runOnClient(
                client -> {
                    client.options.toggleSprint().set(false);
                    client.options.toggleCrouch().set(false);
                });
        this.showInternalSprintValues(false);
    }

    private void showInternalSprintValues(final boolean shown) {
        this.context.runOnClient(
                client -> ConfigUtils.getConfig().toggleSprintHudConfig.showInternalValues = shown);
    }

    private void mobs() {
        this.arrange(
                MOBS,
                SOUTH,
                player -> {
                    give(
                            player,
                            new ItemStack(Items.COD_SPAWN_EGG),
                            new ItemStack(Items.COW_SPAWN_EGG),
                            new ItemStack(Items.SHULKER_SPAWN_EGG),
                            new ItemStack(Items.STICK),
                            new ItemStack(Items.BAT_SPAWN_EGG),
                            new ItemStack(Items.IRON_HOE));
                    // Monsters leave an invulnerable player alone (Player.java:718 in 26.3).
                    player.getAbilities().invulnerable = true;
                });
        this.showOnly();
        this.stage(
                "config.entity",
                "Entity, Position and Reach on",
                "Rotation only with a farming tool",
                () -> {
                    this.openConfig();
                    this.mouse.toggle(ENABLED, "Entity HUD", CORE_SETTINGS);
                    this.mouse.collapse("Entity HUD");
                    this.mouse.toggle("Rotation Only With Farming Tool", "Position HUD");
                    this.mouse.toggle(ENABLED, "Position HUD", CORE_SETTINGS);
                    this.mouse.collapse("Position HUD");
                    this.mouse.toggle(ENABLED, "Reach HUD", CORE_SETTINGS);
                    this.mouse.saveConfig();
                });

        this.stage(
                "position.farming",
                "Position HUD",
                "A hoe or an axe in the hand brings the rotation back",
                () -> {
                    this.click(options -> options.keyHotbarSlots[5]);
                    this.expect(new PositionHud(), " / ");
                    this.glance();
                });
        this.click(options -> options.keyHotbarSlots[0]);

        this.stage(
                "entity.count",
                "Entity HUD and Reach HUD",
                "Loaded entities by group, and the name, distance and coordinates of what you look at",
                () -> {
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
                "position.entities",
                "Position HUD: E counter",
                "Drawn entities out of loaded ones. In third person you are drawn too",
                () -> {
                    this.click(options -> options.keyTogglePerspective);
                    this.glance();
                });
    }

    private void performance() {
        this.showOnly(ConfigUtils.getConfig().reachHudConfig.coreSettings);
        this.context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        this.arrange(MOBS, SOUTH, player -> {});
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.HIDDEN);
        this.stage(
                "config.performance",
                "Network and Performance on, Reach off",
                "The time without AM or PM",
                () -> {
                    this.openConfig();
                    this.mouse.toggle("Twelve Hour Format", "Date/Time HUD");
                    this.mouse.collapse("Date/Time HUD");
                    this.toggleElements("Network HUD", "Performance HUD", "Reach HUD");
                    this.mouse.saveConfig();
                });

        this.stage(
                "performance.network",
                "Performance HUD and Network HUD",
                "Frame rate, memory, GPU and CPU. TPS turns red when the server slows down",
                () -> {
                    this.turnTo(MOBS.add(9.0D, 1.6D, 9.0D), TURN_TICKS);
                    this.turnTo(MOBS.add(9.0D, 1.6D, 0.0D), TURN_TICKS);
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
                    this.context.getInput().holdKey(options -> options.keyUp);
                });
        this.context.getInput().releaseKey(options -> options.keyUp);
        this.server.runOnServer(
                minecraftServer ->
                        run(minecraftServer, "tick rate " + SharedConstants.TICKS_PER_SECOND));
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.TOP_RIGHT);
    }

    private void armourAndEnchantments() {
        this.arrange(
                FIGHT,
                SOUTH,
                player -> {
                    give(
                            player,
                            nearlyBroken(Items.IRON_SWORD),
                            enchanted(player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 5));
                    player.setItemSlot(EquipmentSlot.HEAD, nearlyBroken(Items.IRON_HELMET));
                    player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                    player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                });
        this.showOnly();
        this.stage(
                "armour.vanilla",
                "Armour and held items",
                "Vanilla behavior (the inventory shows a bar, without the uses left)",
                () -> {
                    this.click(options -> options.keyInventory);
                    this.context.waitForScreen(InventoryScreen.class);
                    ClientGameTestMouse.glideTo(this.context, this.menuSlot(HELMET_MENU_SLOT));
                    this.rest(6);
                });
        this.click(options -> options.keyInventory);
        this.stage(
                "config.armour",
                "Config editor",
                "Armour Info HUD on",
                () -> this.switchElements("Armour Info HUD"));

        this.server.runOnServer(
                minecraftServer ->
                        run(
                                minecraftServer,
                                "summon minecraft:husk %s %s %s {Rotation:[180f,0f],PersistenceRequired:1b}"
                                        .formatted(FIGHT.x, FIGHT.y, FIGHT.z + HUSK_START)));
        this.context.waitFor(client -> living(client, EntityTypes.HUSK) != null, TIMEOUT_TICKS);
        this.server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    for (final Entity entity : player.level().getAllEntities()) {
                        if (entity.getType() == EntityTypes.HUSK) {
                            ((Mob) entity).setTarget(player);
                        }
                    }
                });
        this.context.waitFor(
                client ->
                        living(client, EntityTypes.HUSK).distanceTo(client.player)
                                < HUSK_START - 2.2D,
                TIMEOUT_TICKS);
        this.stage(
                "armour.fight",
                "Armour Info HUD",
                "Durability of your armour and both hands. A broken item leaves the list",
                () -> {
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

        this.armourStyle();

        this.arrange(
                FIGHT,
                SOUTH,
                player -> give(player, new ItemStack(Items.IRON_SWORD), enchantedPickaxe(player)));
        this.showOnly();
        this.stage(
                "config.enchant",
                "Config editor",
                "Enchant Info HUD on",
                () -> this.switchElements("Enchant Info HUD"));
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
                    this.glance();
                });

        this.tooltip(false, "Vanilla behavior (every level looks the same)");
        this.tooltip(true, "Enchantments at their maximum level are bold");
    }

    private void tooltip(final boolean highlight, final String subtitle) {
        this.showOnly();
        this.context.runOnClient(
                client -> {
                    ConfigUtils.getConfig().enchantInfoConfig.highlightMaxLevelEnchants = highlight;
                    ConfigUtils.saveConfig();
                });
        this.stage(
                "tooltip." + (highlight ? "on" : "off"),
                "Item tooltips",
                subtitle,
                () -> {
                    this.click(options -> options.keyInventory);
                    this.context.waitForScreen(InventoryScreen.class);
                    ClientGameTestMouse.glideTo(
                            this.context, this.menuSlot(FIRST_HOTBAR_MENU_SLOT + 1));
                    this.rest(6);
                });
        this.click(options -> options.keyInventory);
    }

    private void enchantmentCommands() {
        this.arrange(FIGHT, SOUTH, player -> give(player, new ItemStack(Items.CROSSBOW)));
        this.showOnly();
        this.command(
                "enchants.get",
                "getenchants",
                "Every enchantment the held item can get, with the ones that conflict in groups");
        this.command(
                "enchants.info",
                "getenchantinfo multishot",
                "An enchantment's ID, maximum level, conflicts and items");

        this.arrange(FIGHT, SOUTH, player -> give(player, new ItemStack(Items.IRON_SWORD)));
        this.showOnly(ConfigUtils.getConfig().enchantInfoHudConfig.coreSettings);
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
                "A blacklisted enchantment leaves the missing list. Query shows the blacklist",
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
        this.stage(
                id,
                "/" + command,
                subtitle,
                () -> {
                    this.type(command);
                    this.glance();
                });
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
        this.showOnly();
        captionTop = EFFECT_ICONS_HEIGHT;
        this.stage(
                "effects.off",
                "Status effects",
                "Vanilla behavior (icons without names or time left)",
                () -> {
                    this.context.getInput().holdKey(options -> options.keyUse);
                    this.context.waitFor(
                            client -> !client.player.getActiveEffects().isEmpty(), TIMEOUT_TICKS);
                    this.context.getInput().releaseKey(options -> options.keyUse);
                    this.glance();
                });
        this.stage(
                "config.effects",
                "Config editor",
                "Status Effect HUD on",
                () -> this.switchElements("Status Effect HUD"));
        this.stage(
                "effects.on",
                "Status Effect HUD",
                "Icons, names, levels and time left",
                () -> {
                    this.expect(new StatusEffectHud()::getLines, "Resistance");
                    this.glance();
                    this.click(options -> options.keyHotbarSlots[1]);
                    this.context.getInput().holdKey(options -> options.keyUse);
                    this.context.waitFor(
                            client -> client.player.getActiveEffects().isEmpty(), TIMEOUT_TICKS);
                    this.context.getInput().releaseKey(options -> options.keyUse);
                });
        captionTop = 0;
    }

    private void items() {
        this.dropItems();
        this.showOnly();
        this.stage(
                "items.vanilla",
                "Picking up items",
                "Vanilla behavior (no totals, and no list of what you gained)",
                this::pickItemsUp);

        this.dropItems();
        this.stage(
                "config.items",
                "Config editor",
                "Food, Projectile and Item Log on",
                () -> this.switchElements("Food HUD", "Projectile HUD", "Item Log HUD"));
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
                    this.context.getInput().holdKeyFor(options -> options.keyUse, 22);
                    this.context.waitTicks(4);
                    this.click(options -> options.keyHotbarSlots[2]);
                    for (int thrown = 0; thrown < 3; thrown++) {
                        this.click(options -> options.keyUse);
                    }
                    this.click(options -> options.keyHotbarSlots[7]);
                    this.context.getInput().holdKey(options -> options.keyUse);
                    this.expect(new FoodHud(), "Steak: 5");
                    this.context.getInput().releaseKey(options -> options.keyUse);
                });
    }

    private void pickItemsUp() {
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
                            .setItem(FIRST_BACKPACK_SLOT, new ItemStack(Items.ARROW, 64));
                    player.getInventory()
                            .setItem(FIRST_BACKPACK_SLOT + 1, new ItemStack(Items.BREAD, 64));
                    player.getFoodData().setFoodLevel(12);
                    final List<ItemStack> dropped =
                            List.of(
                                    new ItemStack(Items.ARROW, 16),
                                    new ItemStack(Items.SNOWBALL, 8),
                                    new ItemStack(Items.EGG, 8),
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
        this.showOnly();
        this.stage(
                "config.fishing",
                "Config editor",
                "Fishing HUD on",
                () -> this.switchElements("Fishing HUD"));
        this.cast(
                "fishing.shallow",
                "Shallow water is not open water, so there is no treasure",
                "Open water: no");
        this.click(options -> options.keyUse);

        this.arrange(LAKE, SOUTH, player -> give(player, new ItemStack(Items.FISHING_ROD)));
        this.cast("fishing.open", "Open water, so treasure can be caught", "Open water: yes");
        this.click(options -> options.keyUse);
    }

    private void cast(final String id, final String subtitle, final String expected) {
        this.stage(
                id,
                "Fishing HUD",
                subtitle,
                () -> {
                    this.click(options -> options.keyUse);
                    this.expect(new FishingHud(), expected);
                    this.glance();
                });
    }

    private void waypoints() {
        this.arrange(CAMP, NORTH, player -> {});
        this.showOnly();
        this.context.runOnClient(
                client -> ConfigUtils.getConfig().waypointConfig.showInWorld = true);
        this.stage(
                "waypoints.create",
                "Waypoints",
                "B creates one where you stand. World Centre is always there",
                () -> {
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
                    this.openWaypoints();
                    this.clickWaypoint(1);
                    this.mouse.clickButton("Edit");
                    this.context.waitForScreen(WaypointEditScreen.class);
                    this.rest(8);
                    ClientGameTestStages.hold(() -> this.erase("Waypoint 1".length()));
                    this.context.getInput().typeChars("Camp");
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
                "It deletes the selected waypoint. World Centre is built in and stays",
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
                    this.click(InputConstants.KEY_ESCAPE);
                });
    }

    private void inventoryStats() {
        this.context.runOnClient(
                client -> ConfigUtils.getConfig().waypointConfig.showInWorld = false);
        this.arrange(
                FIGHT,
                SOUTH,
                player ->
                        give(
                                player,
                                enchantedPickaxe(player),
                                new ItemStack(Items.TORCH, 48),
                                new ItemStack(Items.BREAD, 12)));
        this.showOnly();
        this.context.runOnClient(
                client -> {
                    key("key.brainagehud.inventoryStats")
                            .setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_I));
                    KeyMapping.resetMapping();
                });
        this.stage(
                "inventory.stats",
                "Inventory Stats key",
                "Lists every filled slot in chat with its count, item and enchantments",
                () -> {
                    this.click(options -> key("key.brainagehud.inventoryStats"));
                    this.glance();
                });
    }

    private void fullbright() {
        this.arrange(CAVE, SOUTH, player -> give(player, new ItemStack(Items.IRON_PICKAXE)));
        this.stage(
                "fullbright.off",
                "Fullbright",
                "Vanilla behavior (a cave without torches is dark)",
                this::glance);
        this.stage(
                "fullbright.on",
                "/fullbright <amount>",
                "The lowest amount makes it black, and the highest lights everything",
                () -> {
                    this.type("fullbright -1");
                    this.rest(16);
                    this.type("fullbright 1");
                    this.glance();
                });
        ClientGameTestCommands.runCommand(this.context, "fullbright 0");
    }

    private void editor() {
        this.arrange(WALK, EAST, player -> {});
        this.showOnly(ConfigUtils.getConfig().positionHudConfig.coreSettings);
        this.stage(
                "editor",
                "HUD element editor",
                "Numpad Plus: drag or use the arrow keys",
                () -> {
                    this.context.getInput().pressKey(ModKeys.OPEN_ELEMENT_EDITOR);
                    this.context.waitForScreen(HudElementEditor.class);
                    this.settleCursor();
                    final Vec2 centre = this.positionHudCentre();
                    this.mouse.drag(centre, new Vec2(centre.x + 90.0F, centre.y + 110.0F));
                    for (int nudge = 0; nudge < 3; nudge++) {
                        this.click(InputConstants.KEY_DOWN);
                    }
                    this.rest(6);
                    this.mouse.pointAtButton("Help");
                    this.rest(30);
                    this.mouse.clickButton("Save & Close");
                });
    }

    private void armourStyle() {
        this.arrange(FIGHT, SOUTH, BrainageHudShowcase::wearArmour);
        this.showOnly(ConfigUtils.getConfig().armourInfoHudConfig.coreSettings);
        this.stage(
                "armour.size",
                "Armour Info HUD",
                "Style Overrides sets the size of the numbers",
                () -> {
                    this.openConfig();
                    this.mouse.slide(
                            "Size",
                            1.0F,
                            "Armour Info HUD",
                            CORE_SETTINGS,
                            STYLE_OVERRIDES,
                            LINES,
                            "Numbers");
                    this.mouse.saveConfig();
                });
        this.stage(
                "armour.names",
                "Armour Info HUD",
                "Show Item Names lists each item with its name",
                () -> {
                    this.openConfig();
                    this.mouse.toggle("Show Item Names", "Armour Info HUD");
                    this.mouse.saveConfig();
                });
        this.context.runOnClient(
                client -> {
                    final var armour = ConfigUtils.getConfig().armourInfoHudConfig;
                    armour.showItemNames = false;
                    armour.coreSettings.elementOverrides.lines =
                            new ArmourInfoHudConfig().coreSettings.elementOverrides.lines;
                    ConfigUtils.saveConfig();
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
        this.arrange(FIGHT, SOUTH, player -> {});
        this.showOnly(ConfigUtils.getConfig().positionHudConfig.coreSettings);
        this.setAvoidVanillaHud(false);
        this.stage(
                "game_hud.off",
                "Avoid Vanilla HUD off",
                "The scoreboard covers the elements on its side",
                () -> {
                    this.server.runOnServer(BrainageHudShowcase::showGameHud);
                    this.glance();
                });
        this.server.runOnServer(BrainageHudShowcase::hideGameHud);
        this.setAvoidVanillaHud(true);
        this.stage(
                "game_hud.on",
                "Avoid Vanilla HUD on (default)",
                "Elements make room for boss bars, status effects, the scoreboard and the hotbar",
                () -> {
                    this.server.runOnServer(BrainageHudShowcase::showGameHud);
                    this.context.waitFor(
                            client ->
                                    ConfigUtils.getConfig().keystrokesHudConfig.coreSettings.shiftX
                                            != 0,
                            TIMEOUT_TICKS);
                    this.glance();
                });
        this.stage(
                "game_hud.gone",
                "Avoid Vanilla HUD on (default)",
                "They move back to their places afterwards",
                () -> {
                    this.server.runOnServer(BrainageHudShowcase::hideGameHud);
                    this.context.waitFor(
                            client ->
                                    ConfigUtils.getConfig().keystrokesHudConfig.coreSettings.shiftX
                                            == 0,
                            TIMEOUT_TICKS);
                    this.glance();
                });
    }

    private void setAvoidVanillaHud(final boolean avoids) {
        this.context.runOnClient(client -> libraryConfig().avoidVanillaHud = avoids);
    }

    private static void showGameHud(final MinecraftServer server) {
        run(server, "bossbar add film:dragon \"Ender Dragon\"");
        run(server, "bossbar set film:dragon color pink");
        run(server, "bossbar set film:dragon value 80");
        run(server, "bossbar set film:dragon players @a");
        run(server, "scoreboard objectives add kills dummy \"Kills\"");
        for (int player = 0; player < SCORES; player++) {
            run(
                    server,
                    "scoreboard players set Player_%c kills %d"
                            .formatted((char) ('A' + player), SCORES - player));
        }
        run(server, "scoreboard objectives setdisplay sidebar kills");
    }

    private static void hideGameHud(final MinecraftServer server) {
        run(server, "bossbar remove film:dragon");
        run(server, "scoreboard objectives remove kills");
    }

    /** The settings that every element follows, and the ones of a single line. */
    private void styles() {
        this.arrange(WALK, EAST, player -> give(player, new ItemStack(Items.ARROW, 64)));
        this.showOnly(
                ConfigUtils.getConfig().positionHudConfig.coreSettings,
                ConfigUtils.getConfig().projectileHudConfig.coreSettings);
        this.stage(
                "style.line",
                "Settings of one line",
                "Show Name brings back the name of the light line",
                () -> {
                    this.openConfig();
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
                    "Numpad Enter: HudRendererLib's config editor",
                    TEXT_ALIGNMENT + ": " + alignment,
                    () -> {
                        this.chooseForAll(TEXT_ALIGNMENT, alignment.toString());
                        this.context.waitFor(
                                client -> libraryConfig().textAlignment == alignment,
                                TIMEOUT_TICKS);
                    });
        }
        this.context.runOnClient(
                client ->
                        ConfigUtils.getConfig()
                                        .positionHudConfig
                                        .coreSettings
                                        .elementOverrides
                                        .numberSpacing =
                                EnumNumberSpacingOverride.GLOBAL);
        this.stage(
                "style.spacing",
                NUMBER_SPACING_SETTING + ": " + EnumNumberSpacing.FILL,
                "Leading zeros keep the numbers as long as they can get",
                () -> {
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
                            player.level(), stand.x, stand.y, stand.z, Set.of(), yaw, 0.0F, true);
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
            this.look(side.toYRot());
            ClientGameTestWaits.waitForWholeView(
                    this.context, LOOKED_AROUND_TICKS, LOAD_TIMEOUT_TICKS);
        }
        this.look(yaw);
        ClientGameTestWaits.waitForWholeView(this.context, SETTLED_TICKS, LOAD_TIMEOUT_TICKS);
    }

    private void look(final float yaw) {
        this.context.runOnClient(client -> client.player.setYRot(yaw));
        this.context.waitTick();
    }

    private void showOnly(final CoreSettings... shown) {
        this.context.runOnClient(
                client -> {
                    final ModConfig config = ConfigUtils.getConfig();
                    final Set<CoreSettings> on = new java.util.HashSet<>(List.of(shown));
                    if (config.dateTimeHudConfig.coreSettings.enabled) {
                        on.add(config.dateTimeHudConfig.coreSettings);
                        on.add(config.keystrokesHudConfig.coreSettings);
                    }
                    for (final ICoreHudElement<? extends ICoreSettingsContainer> element :
                            HudRenderer.REGISTERED_ELEMENTS) {
                        final CoreSettings settings = element.getElementConfig().getCoreSettings();
                        settings.enabled = on.stream().anyMatch(kept -> kept == settings);
                    }
                    ConfigUtils.saveConfig();
                });
    }

    /** Shows as much as each element can, at its default place under the stopwatch and captions. */
    private static void configure() {
        final ModConfig config = ConfigUtils.getConfig();
        for (final ICoreHudElement<? extends ICoreSettingsContainer> element :
                HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            settings.enabled = false;
            if (settings.elementAnchor == EnumElementAnchor.TOP_LEFT) {
                settings.y += STOPWATCH_HEIGHT;
            } else if (settings.elementAnchor == EnumElementAnchor.TOP_RIGHT) {
                settings.y += CAPTIONS_HEIGHT;
            }
        }

        config.positionHudConfig.showPosition = true;
        config.positionHudConfig.showChunkPosition = true;
        config.positionHudConfig.cCounter = true;
        config.positionHudConfig.eCounter = true;
        config.positionHudConfig.showDirection = true;
        config.positionHudConfig.showRotation = true;
        config.positionHudConfig.showTrueYaw = true;
        config.positionHudConfig.rotationOnlyWithFarmingTool = false;
        config.positionHudConfig.showLight = true;
        config.positionHudConfig.showBiome = true;
        config.performanceHudConfig.showRamUsage = true;
        config.performanceHudConfig.showCpuUsage = true;
        config.performanceHudConfig.showGpuUsage = true;
        config.performanceHudConfig.showGpuFrameTime = true;
        config.reachHudConfig.showName = true;
        config.reachHudConfig.showCoordinates = true;
        config.armourInfoHudConfig.showMainHand = true;
        config.armourInfoHudConfig.showOffHand = true;
        config.keystrokesHudConfig.clicksPerSecondFormat = EnumClicksPerSecondFormat.BOTH;
        config.enchantInfoHudConfig.compactMode = true;
        config.projectileHudConfig.showSlotCounts = true;
        config.itemLogHudConfig.maxEntries = ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES;
        config.foodHudConfig.showSlotCounts = true;
        config.motionHudConfig.showAxes = true;
        config.motionHudConfig.showHorizontalSpeed = true;
        config.motionHudConfig.showBlocksPerTick = true;
        config.dateTimeHudConfig.showTimezone = true;
        config.waypointConfig.showInWorld = false;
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
        final ServerLevel level = server.overworld();
        generateGround(level);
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
        ClientGameTestRecorder.showStep(this.context, id, title, subtitle);
        this.collectFault(id, action);
        this.collectFault(id, () -> ClientGameTestStages.endStage(this.context, id));
    }

    /** The picture may stand still while the viewer reads it. */
    private void rest(final int ticks) {
        ClientGameTestStages.hold(this.context, ticks);
    }

    /** Reading time in which the picture does not stand still. */
    private void glance() {
        final Vec2 view = this.context.computeOnClient(client -> client.player.getRotationVector());
        this.turnTo(this.ahead(view.x, view.y + GLANCE_DEGREES), TURN_TICKS);
        this.turnTo(this.ahead(view.x, view.y), TURN_TICKS);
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

    private void switchElements(final String... elements) {
        this.openConfig();
        this.toggleElements(elements);
        this.mouse.saveConfig();
    }

    private void toggleElements(final String... elements) {
        for (int index = 0; index < elements.length; index++) {
            this.mouse.toggle(ENABLED, elements[index], CORE_SETTINGS);
            if (index + 1 < elements.length) {
                this.mouse.collapse(elements[index]);
            }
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
        ClientGameTestStages.hold(
                () -> ClientGameTestCommands.typeCommand(this.context, command, TYPED_TICKS));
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

    /**
     * The click holds the attack key for two ticks, because the filmed Keystrokes HUD shows a key
     * only while a frame sees it down.
     */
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

    private Vec2 positionHudCentre() {
        return this.context.computeOnClient(
                client -> {
                    final int id = ConfigUtils.getConfig().positionHudConfig.coreSettings.elementId;
                    final ElementCorners corners =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(id).corners;
                    return new Vec2(
                            (corners.left + corners.right) / 2.0F,
                            (corners.top + corners.bottom) / 2.0F);
                });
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
