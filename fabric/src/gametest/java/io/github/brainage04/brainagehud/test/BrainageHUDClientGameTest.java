package io.github.brainage04.brainagehud.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.hud.basic.NetworkHudConfig;
import io.github.brainage04.brainagehud.event.ModClickEvents;
import io.github.brainage04.brainagehud.event.ModTooltipEvents;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.FoodHud;
import io.github.brainage04.brainagehud.hud.NetworkHud;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.hud.ProjectileHud;
import io.github.brainage04.brainagehud.hud.StatusEffectHud;
import io.github.brainage04.brainagehud.hud.ToggleSprintHud;
import io.github.brainage04.brainagehud.hud.custom.EnchantInfoHud;
import io.github.brainage04.brainagehud.screen.WaypointEditScreen;
import io.github.brainage04.brainagehud.screen.WaypointsScreen;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointActions;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.sdl.SDLVideo;

@SuppressWarnings("UnstableApiUsage")
public final class BrainageHUDClientGameTest implements FabricClientGameTest {
    private static final double WORLD_CENTRE_SCREEN_X_RATIO = 0.7295D;
    private static final double WORLD_CENTRE_ABOVE_GROUND_Y_RATIO = 0.54D;
    private static final double WORLD_CENTRE_BELOW_GROUND_Y_RATIO = 0.62D;
    private static final int WORLD_CENTRE_SEARCH_RADIUS_DIVISOR = 80;
    private static final int WORLD_CENTRE_MIN_SEARCH_RADIUS_PX = 8;
    private static final int WORLD_CENTRE_BEAM_MIN_CHANNEL = 150;
    private static final int WORLD_CENTRE_GRASS_MAX_RED_OR_BLUE = 120;
    private static final Path WAYPOINTS_FILE =
            FabricLoader.getInstance().getGameDir().resolve("config/brainagehud/waypoints.json");
    private static final Path KEPT_WAYPOINTS_FILE =
            WAYPOINTS_FILE.resolveSibling("waypoints.json.unreadable");
    private static final String UNREADABLE_WAYPOINTS = "{\"server/example.org\": [{\"name\": ";
    private static final int WAYPOINT_LIST_TOP = 32;
    private static final int WAYPOINT_ROW_HEIGHT = 24;

    @Override
    public void runTest(final ClientGameTestContext context) {
        context.runOnClient(client -> writeUnreadableWaypoints());
        final Properties serverProperties = ClientGameTestServers.flatServerProperties();
        context.runOnClient(
                client -> {
                    final boolean recording = ClientGameTestRecordingSession.isEnabled();
                    final Window window = client.getWindow();
                    window.setWindowed(recording ? 1920 : 854, recording ? 1080 : 480);
                    SDLVideo.SDL_SetWindowPosition(window.handle(), 0, 0);
                    client.options.fullscreen().set(false);
                    // film-setting: recording window is 1080p at scale 2
                    client.options.guiScale().set(recording ? 2 : 1);
                    client.resizeGui();
                });
        context.waitTicks(5);

        ClientGameTestServers.withDedicatedServer(
                context,
                serverProperties,
                "BrainageHUD visual showcase GameTest",
                server -> {
                    ShowcaseConfigSnapshot configSnapshot = null;
                    try {
                        server.runOnServer(
                                minecraftServer ->
                                        preparePlayer(
                                                minecraftServer
                                                        .getPlayerList()
                                                        .getPlayers()
                                                        .getFirst()));
                        ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                        context.waitTicks(40);

                        context.runOnClient(client -> client.gui.setScreen(new HudElementEditor()));
                        context.waitTicks(5);
                        // leaving the editor with Escape reloads the configs from disk, replacing
                        // every config object,
                        // so it runs before the showcase configures them
                        context.runOnClient(
                                client ->
                                        ((HudElementEditor) client.gui.screen())
                                                .closeWithoutSaving());
                        context.waitTicks(5);
                        context.runOnClient(client -> assertEditorKnowsEveryElement());
                        context.runOnClient(client -> assertDefaultKeys());
                        configSnapshot =
                                context.computeOnClient(client -> configureAndAssertShowcase());
                        ClientGameTestRecorder.startRecording(context);

                        ClientGameTestRecorder.showStep(
                                context,
                                "position-and-counters",
                                "Position and corrected C-counter",
                                "The top-left HUD shows the fixed player position, chunk coordinates, rendered-section C-counter, entity counter, and direction.");
                        context.waitTicks(80);

                        ClientGameTestRecorder.showStep(
                                context,
                                "performance-and-network",
                                "Basic performance HUDs",
                                "Performance, network, reach, and toggle-sprint HUDs remain visible against the local dedicated-server fixture.");
                        context.waitTicks(60);
                        // the dedicated server has reported its game time every second for several
                        // seconds by now
                        context.runOnClient(client -> assertNetworkHudShowsServerTps());
                        final int[] networkHudPingConfig =
                                context.computeOnClient(client -> beginNetworkHudPingCheck());
                        context.waitTicks(10);
                        context.runOnClient(client -> endNetworkHudPingCheck(networkHudPingConfig));
                        context.runOnClient(client -> assertToggleSprintHudShowsVanillaSprint());

                        ClientGameTestRecorder.showStep(
                                context,
                                "custom-huds",
                                "Armor and keystrokes HUDs",
                                "The equipped diamond armor and main-hand tool populate Armor Info while the WASD, space, and mouse controls populate Keystrokes.");
                        context.waitTicks(40);
                        for (int click = 0; click < 3; click++) {
                            context.getInput().pressKey(options -> options.keyAttack);
                        }
                        context.runOnClient(client -> assertAttackClicksCounted(3));
                        context.waitTicks(60);

                        ClientGameTestRecorder.showStep(
                                context,
                                "enchant-info",
                                "Enchant info HUD",
                                "The enchanted pickaxe in the main hand populates Enchant Info with its enchantments and the ones still missing from it.");
                        context.waitTicks(60);
                        context.runOnClient(client -> assertEnchantInfoHudShowsHeldItem());
                        System.out.println(
                                "[STDOUT]: Enchant info HUD screenshot: "
                                        + context.takeScreenshot("enchant-info-hud"));

                        ClientGameTestRecorder.showStep(
                                context,
                                "status-effects",
                                "Status Effect HUD",
                                "The Status Effect HUD lists Speed II with its time left and the infinite Regeneration, each with its full-size effect icon on the left and the name above the time left. By default the game's own icons are hidden while the HUD is on and the top-right HUDs stay put; with Hide Vanilla Status Effects off the icons return and the top-right HUDs move down; with Show Vanilla Status Effects off the icons disappear again and the top-right HUDs move back up.");
                        context.runOnClient(
                                client ->
                                        assertHudLines(
                                                "Status Effect",
                                                new StatusEffectHud().getLines(),
                                                List.of()));
                        server.runOnServer(
                                minecraftServer -> {
                                    final ServerPlayer player =
                                            minecraftServer.getPlayerList().getPlayers().getFirst();
                                    // just under 84 seconds, so it reads 1:23 for the next 19 ticks
                                    player.addEffect(
                                            new MobEffectInstance(MobEffects.SPEED, 1679, 1));
                                    player.addEffect(
                                            new MobEffectInstance(
                                                    MobEffects.REGENERATION,
                                                    MobEffectInstance.INFINITE_DURATION));
                                });
                        context.waitTicks(5);
                        context.runOnClient(
                                client -> {
                                    assertHudLines(
                                            "Status Effect",
                                            new StatusEffectHud().getLines(),
                                            List.of("Speed II: 1:23", "Regeneration: Infinite"));
                                });
                        System.out.println(
                                "[STDOUT]: Status Effect HUD screenshot: "
                                        + context.takeScreenshot("status-effect-hud"));
                        if (!ClientGameTestRecordingSession.isEnabled()) {
                            System.out.println(
                                    "[STDOUT]: Status Effect HUD large screenshot: "
                                            + takeLargeScreenshot(
                                                    context, "status-effect-hud-large"));
                        }
                        context.runOnClient(
                                client -> {
                                    ConfigUtils.getConfig().statusEffectHudConfig.showDurations =
                                            false;
                                    assertHudLines(
                                            "Status Effect",
                                            new StatusEffectHud().getLines(),
                                            List.of("Speed II", "Regeneration"));
                                });
                        context.waitTicks(40);
                        if (!ClientGameTestRecordingSession.isEnabled()) {
                            System.out.println(
                                    "[STDOUT]: Status Effect HUD without durations large screenshot: "
                                            + takeLargeScreenshot(
                                                    context,
                                                    "status-effect-hud-no-durations-large"));
                        }
                        context.runOnClient(
                                client -> {
                                    ConfigUtils.getConfig().statusEffectHudConfig.showDurations =
                                            true;
                                    ConfigUtils.getConfig()
                                                    .statusEffectHudConfig
                                                    .hideVanillaStatusEffects =
                                            false;
                                });
                        context.waitTicks(40);
                        System.out.println(
                                "[STDOUT]: Vanilla status effects shown screenshot: "
                                        + context.takeScreenshot("vanilla-status-effects-shown"));
                        context.runOnClient(
                                client -> {
                                    libraryConfig().showVanillaStatusEffects = false;
                                });
                        context.waitTicks(40);
                        context.runOnClient(
                                _ -> {
                                    final CoreSettings keys =
                                            ConfigUtils.getConfig()
                                                    .keystrokesHudConfig
                                                    .coreSettings;
                                    if (keys.shiftX != 0 || keys.shiftY != 0) {
                                        throw new AssertionError(
                                                "Effects hidden by the library still move the keys");
                                    }
                                });
                        System.out.println(
                                "[STDOUT]: Vanilla status effects hidden screenshot: "
                                        + context.takeScreenshot("vanilla-status-effects-hidden"));
                        context.runOnClient(
                                client -> {
                                    libraryConfig().showVanillaStatusEffects = true;
                                    ConfigUtils.getConfig()
                                                    .statusEffectHudConfig
                                                    .hideVanillaStatusEffects =
                                            true;
                                });
                        server.runOnServer(
                                minecraftServer ->
                                        minecraftServer
                                                .getPlayerList()
                                                .getPlayers()
                                                .getFirst()
                                                .removeAllEffects());
                        context.waitTicks(5);
                        context.runOnClient(client -> assertStatusEffectHudHasNoBounds());

                        ClientGameTestRecorder.showStep(
                                context,
                                "inventory-trackers",
                                "Motion, entity and inventory trackers",
                                "Under their bold headers, the Projectile HUD counts 96 arrows over two slots and 16 ender pearls, and the Food HUD lists the bread and steak in inventory order.");
                        context.runOnClient(
                                client -> {
                                    assertHudLines(
                                            "Projectile",
                                            new ProjectileHud().getLines(),
                                            List.of(
                                                    "Projectiles:",
                                                    "Arrows: 96 [64, 32]",
                                                    "Ender Pearls: 16"));
                                    assertHudLines(
                                            "Food",
                                            new FoodHud().getLines(),
                                            List.of("Food:", "Bread: 12", "Steak: 5"));
                                });
                        context.waitTicks(60);
                        System.out.println(
                                "[STDOUT]: Inventory trackers screenshot: "
                                        + context.takeScreenshot("inventory-trackers"));

                        exerciseEnchantCommands(context);
                        exerciseInventoryStats(context);

                        ClientGameTestRecorder.showStep(
                                context,
                                "waypoints",
                                "Waypoints",
                                "The Create Waypoint key saves a waypoint where the player stands and the Manage Waypoints key opens the waypoint screen.");
                        context.getInput()
                                .pressKey(KeyMapping.get("key.brainagehud.createWaypoint"));
                        context.waitTicks(20);
                        context.runOnClient(client -> assertQuickWaypointCreated());
                        assertUnreadableWaypointsKept();
                        context.getInput()
                                .pressKey(KeyMapping.get("key.brainagehud.manageWaypoints"));
                        context.waitTicks(40);
                        context.runOnClient(
                                client -> {
                                    if (!(client.gui.screen() instanceof WaypointsScreen)) {
                                        throw new AssertionError(
                                                "Expected the Manage Waypoints key to open the waypoint screen, but the screen is "
                                                        + client.gui.screen()
                                                        + ".");
                                    }
                                });
                        clickAt(
                                context,
                                context.computeOnClient(
                                        client -> client.getWindow().getGuiScaledWidth() / 2),
                                40);
                        context.runOnClient(
                                client ->
                                        assertButtons(
                                                client,
                                                Map.of(
                                                        "Edit", false, "Delete", false, "Hide",
                                                        true)));
                        System.out.println(
                                "[STDOUT]: Waypoints screen screenshot: "
                                        + context.takeScreenshot("waypoints-screen"));
                        clickButton(context, "Hide");
                        context.runOnClient(
                                client -> {
                                    if (ConfigUtils.getConfig().waypointConfig.showWorldCentre) {
                                        throw new AssertionError(
                                                "Expected Hide on the World Centre to turn Show World Centre off.");
                                    }
                                    assertButtons(client, Map.of("Show", true));
                                });
                        clickButton(context, "Show");
                        context.runOnClient(
                                client -> {
                                    if (!ConfigUtils.getConfig().waypointConfig.showWorldCentre) {
                                        throw new AssertionError(
                                                "Expected Show on the World Centre to turn Show World Centre back on.");
                                    }
                                });
                        context.runOnClient(client -> client.gui.setScreen(null));
                        context.waitTicks(20);

                        ClientGameTestRecorder.showStep(
                                context,
                                "chat-feedback",
                                "Chat feedback",
                                "Every message starts with a grey [BrainageHUD] prefix: the Create Waypoint key's confirmation is green, wrong /waypoints input gets a red usage error, and /waypoints list sends one white header followed by unprefixed lines.");
                        final Set<Component> chat = new LinkedHashSet<>();
                        // the filter sees every chat message, including those already shown,
                        // whenever the chat is laid out again
                        context.runOnClient(
                                client ->
                                        client.gui
                                                .hud
                                                .getChat()
                                                .setVisibleMessageFilter(
                                                        message -> {
                                                            chat.add(message.content());
                                                            return true;
                                                        }));
                        runClientCommand(context, "waypoints add");
                        runClientCommand(context, "waypoints add Base 1 two 3");
                        runClientCommand(context, "waypoints list");
                        context.waitTicks(10);
                        context.runOnClient(
                                client -> {
                                    client.gui
                                            .hud
                                            .getChat()
                                            .setVisibleMessageFilter(message -> true);
                                    assertChatMessage(
                                            chat,
                                            "[BrainageHUD] Created waypoint Waypoint 1 at 12, -60, -9.",
                                            "Created waypoint ",
                                            ChatFormatting.GREEN);
                                    assertChatMessage(
                                            chat,
                                            "[BrainageHUD] Usage: /waypoints add <name> [<x> <y> <z>]",
                                            "Usage: ",
                                            ChatFormatting.RED);
                                    assertChatMessage(
                                            chat,
                                            "[BrainageHUD] X, Y and Z must be whole numbers.",
                                            "X, Y and Z",
                                            ChatFormatting.RED);
                                    assertChatMessage(
                                            chat,
                                            "[BrainageHUD] Waypoints:",
                                            "Waypoints:",
                                            ChatFormatting.WHITE);
                                    assertChatMessage(
                                            chat,
                                            " - Waypoint 1 12, -60, -9 (Overworld)",
                                            " - ",
                                            ChatFormatting.WHITE);
                                });
                        System.out.println(
                                "[STDOUT]: Chat feedback screenshot: "
                                        + context.takeScreenshot("chat-feedback"));
                        exerciseWaypointDeleteKey(context);
                        exerciseWaypointCommands(context);

                        ClientGameTestRecorder.showStep(
                                context,
                                "waypoints-in-world",
                                "Waypoints in the world",
                                "From twelve blocks away the new waypoint shows its beam, gem, ground pulse and name label; a waypoint 300 blocks away shows a beam and its distance, and the white World Centre beacon stands at 0, 63, 0. Close beams span the full height of the world at true depth, while distant beams project inside the fog and reach vanilla sky height.");
                        context.runOnClient(
                                client ->
                                        WaypointActions.create(
                                                "Far Base", new BlockPos(100, -60, 300)));
                        server.runOnServer(
                                minecraftServer -> {
                                    final ServerPlayer player =
                                            minecraftServer.getPlayerList().getPlayers().getFirst();
                                    player.teleportTo(12.5D, -60.0D, -20.5D);
                                    player.setYRot(0.0F);
                                    player.setXRot(0.0F);
                                });
                        context.waitTicks(60);
                        final Path waypointsScreenshot =
                                context.takeScreenshot("waypoints-in-world");
                        System.out.println(
                                "[STDOUT]: Waypoints in world screenshot: " + waypointsScreenshot);
                        assertWorldCentreBeamStopsAtGround(waypointsScreenshot);
                        context.runOnClient(client -> WaypointActions.remove("Far Base"));
                        server.runOnServer(
                                minecraftServer ->
                                        minecraftServer
                                                .getPlayerList()
                                                .getPlayers()
                                                .getFirst()
                                                .teleportTo(12.5D, -60.0D, -8.5D));
                        context.waitTicks(20);

                        ClientGameTestRecorder.showStep(
                                context,
                                "fishing",
                                "Fishing HUD",
                                "The Fishing HUD stays empty until the bobber is cast, then reports open water, possible treasure and the chances of fish, treasure and junk for a bobber in a wide, deep pool.");
                        context.runOnClient(client -> assertFishingHudLines(List.of()));
                        context.getInput().pressKey(options -> options.keyHotbarSlots[1]);
                        context.waitTicks(5);
                        context.getInput().pressKey(options -> options.keyUse);
                        context.waitTicks(60);
                        context.runOnClient(
                                client ->
                                        assertFishingHudLines(
                                                List.of(
                                                        "Open water: yes",
                                                        "Treasure: possible",
                                                        "Chances: Fish 85%, Treasure 5%, Junk 10%")));
                        System.out.println(
                                "[STDOUT]: Fishing HUD screenshot: "
                                        + context.takeScreenshot("fishing-hud"));
                        final BlockPos bobber =
                                context.computeOnClient(
                                        client -> client.player.fishing.blockPosition());
                        server.runOnServer(
                                minecraftServer ->
                                        minecraftServer
                                                .overworld()
                                                .setBlockAndUpdate(
                                                        bobber.east(2),
                                                        Blocks.STONE.defaultBlockState()));
                        context.waitTicks(5);
                        context.runOnClient(
                                client ->
                                        assertFishingHudLines(
                                                List.of(
                                                        "Open water: no",
                                                        "Needs 5x5 water, 2 deep, open above",
                                                        "Chances: Fish 89%, Treasure 0%, Junk 11%")));
                        exerciseFullbright(context, server);
                    } finally {
                        if (configSnapshot != null) {
                            final ShowcaseConfigSnapshot snapshotToRestore = configSnapshot;
                            context.runOnClient(client -> snapshotToRestore.restore());
                        }
                    }
                });
    }

    private static Path takeLargeScreenshot(
            final ClientGameTestContext context, final String name) {
        final int[] original =
                context.computeOnClient(
                        client ->
                                new int[] {
                                    client.getWindow().getWidth(),
                                    client.getWindow().getHeight(),
                                    client.options.guiScale().get(),
                                    client.getWindow().getGuiScaledWidth(),
                                    client.getWindow().getGuiScaledHeight()
                                });
        // the GUI scale option only accepts scales the current window fits, so the window grows
        // first
        context.getInput().resizeWindow(original[3] * 4, original[4] * 4);
        context.runOnClient(
                client -> {
                    // film-setting: resize check, outside recordings
                    client.options.guiScale().set(4);
                    client.resizeGui();
                    final Window window = client.getWindow();
                    if (window.getGuiScale() != 4
                            || window.getGuiScaledWidth() != original[3]
                            || window.getGuiScaledHeight() != original[4]) {
                        throw new AssertionError(
                                "Expected a %dx%d GUI at scale 4 for the large screenshot, got %dx%d at scale %d"
                                        .formatted(
                                                original[3],
                                                original[4],
                                                window.getGuiScaledWidth(),
                                                window.getGuiScaledHeight(),
                                                window.getGuiScale()));
                    }
                });
        context.waitTick();
        try {
            return context.takeScreenshot(name);
        } finally {
            // film-setting: restores the scale after the resize check
            context.runOnClient(client -> client.options.guiScale().set(original[2]));
            context.getInput().resizeWindow(original[0], original[1]);
            context.waitTick();
        }
    }

    private static void exerciseEnchantCommands(final ClientGameTestContext context) {
        context.runOnClient(client -> assertTooltipHighlighting(client));
        ClientGameTestRecorder.showStep(
                context,
                "enchant-commands",
                "Enchantment commands",
                "The held pickaxe and a named mace list their enchantments; lookup accepts IDs, names and partial names, and blacklist edits give success and duplicate warnings.");
        final Set<Component> chat = new LinkedHashSet<>();
        final List<String> original =
                context.computeOnClient(
                        client ->
                                List.copyOf(
                                        ConfigUtils.getConfig()
                                                .enchantInfoConfig
                                                .blacklistedEnchantmentIds));
        context.runOnClient(
                client ->
                        client.gui
                                .hud
                                .getChat()
                                .setVisibleMessageFilter(
                                        message -> {
                                            chat.add(message.content());
                                            return true;
                                        }));
        try {
            commandAndCheck(
                    context,
                    chat,
                    "getenchants",
                    "[BrainageHUD] Acceptable enchants for Diamond Pickaxe:");
            commandAndCheck(
                    context,
                    chat,
                    "getenchants minecraft:mace",
                    "[BrainageHUD] Acceptable enchants for Mace:");
            commandAndCheck(
                    context, chat, "getenchantinfo minecraft:fortune", "ID: minecraft:fortune");
            commandAndCheck(
                    context,
                    chat,
                    "getenchantinfo \"Fortune\"",
                    "[BrainageHUD] Enchant info for Fortune:");
            commandAndCheck(
                    context,
                    chat,
                    "getenchantinfo \"protect\"",
                    "[BrainageHUD] No exact match found. Potential matches:");
            commandAndCheck(
                    context,
                    chat,
                    "getenchantinfo \"not an enchantment\"",
                    "[BrainageHUD] No potential matches found!");
            context.runOnClient(
                    client ->
                            ConfigUtils.getConfig()
                                    .enchantInfoConfig
                                    .blacklistedEnchantmentIds
                                    .remove("minecraft:unbreaking"));
            commandAndCheck(
                    context,
                    chat,
                    "blacklistedenchants add minecraft:unbreaking",
                    "[BrainageHUD] Unbreaking is now blacklisted.");
            commandAndCheck(
                    context,
                    chat,
                    "blacklistedenchants add minecraft:unbreaking",
                    "[BrainageHUD] Unbreaking is already blacklisted!");
            commandAndCheck(context, chat, "blacklistedenchants query", " - Unbreaking");
            commandAndCheck(
                    context,
                    chat,
                    "blacklistedenchants remove minecraft:unbreaking",
                    "[BrainageHUD] Unbreaking is no longer blacklisted.");
            commandAndCheck(
                    context,
                    chat,
                    "blacklistedenchants remove minecraft:unbreaking",
                    "[BrainageHUD] Unbreaking is not blacklisted!");
        } finally {
            context.runOnClient(
                    client -> {
                        client.gui.hud.getChat().setVisibleMessageFilter(message -> true);
                        ConfigUtils.getConfig().enchantInfoConfig.blacklistedEnchantmentIds =
                                new java.util.ArrayList<>(original);
                        ConfigUtils.saveConfig();
                    });
        }
    }

    private static void commandAndCheck(
            final ClientGameTestContext context,
            final Set<Component> chat,
            final String command,
            final String expected) {
        final String screenshotName = command.replaceAll("[^a-zA-Z0-9]+", "-");
        ClientGameTestRecorder.showStep(
                context,
                "command-" + screenshotName,
                "/" + command,
                "Expanded chat shows the complete command response.");
        context.runOnClient(
                client -> {
                    chat.clear();
                    client.gui.hud.getChat().clearMessages(false);
                });
        runClientCommand(context, command);
        context.waitTicks(5);
        context.runOnClient(
                client -> {
                    if (chat.stream().noneMatch(line -> line.getString().equals(expected))) {
                        throw new AssertionError(
                                "Command /"
                                        + command
                                        + " did not print "
                                        + expected
                                        + "; got "
                                        + chat);
                    }
                });
        context.getInput().pressKey(options -> options.keyChat);
        try {
            context.waitTicks(35);
            context.takeScreenshot(screenshotName);
        } finally {
            context.runOnClient(client -> client.gui.setScreen(null));
        }
    }

    private static void assertEnchantedToolIsReadable(
            final Minecraft client, final Set<Component> chat) {
        final Component tool =
                chat.stream()
                        .filter(line -> line.getString().startsWith("Slot 0: "))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("Slot 0 is missing from " + chat));
        final String text = tool.getString();
        if (!text.startsWith("Slot 0: 1 × [Diamond Pickaxe] ")
                || !Set.of(text.substring(text.indexOf(']') + 2).split(", "))
                        .equals(Set.of("Efficiency III", "Unbreaking III", "Mending"))) {
            throw new AssertionError("Inventory Stats is hard to read: " + text);
        }
        final Set<TextColor> colours = new HashSet<>();
        tool.visit(
                (style, part) -> {
                    colours.add(style.getColor());
                    return Optional.empty();
                },
                Style.EMPTY);
        if (colours.size() < 3) {
            throw new AssertionError("Inventory Stats needs colours, but has only " + colours);
        }
        if (client.font.split(tool, ChatComponent.getWidth(1)).size() > 2) {
            throw new AssertionError("Inventory Stats needs more than two lines for " + text);
        }
    }

    private static void exerciseInventoryStats(final ClientGameTestContext context) {
        ClientGameTestRecorder.showStep(
                context,
                "inventory-stats",
                "Inventory Stats includes armour",
                "The Inventory Stats key lists every occupied slot, including all four armour slots and the off hand.");
        final Set<Component> chat = new LinkedHashSet<>();
        final KeyMapping key = KeyMapping.get("key.brainagehud.inventoryStats");
        final String previousKey = context.computeOnClient(client -> key.saveString());
        context.runOnClient(
                client -> {
                    key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_I));
                    KeyMapping.resetMapping();
                    client.gui.hud.getChat().clearMessages(false);
                    client.gui
                            .hud
                            .getChat()
                            .setVisibleMessageFilter(
                                    message -> {
                                        chat.add(message.content());
                                        return true;
                                    });
                });
        try {
            context.getInput().pressKey(key);
            context.waitTicks(10);
            context.runOnClient(
                    client -> {
                        assertEnchantedToolIsReadable(client, chat);
                        for (String expected :
                                List.of(
                                        "Feet: 1 × [Diamond Boots]",
                                        "Legs: 1 × [Diamond Leggings]",
                                        "Chest: 1 × [Diamond Chestplate]",
                                        "Head: 1 × [Diamond Helmet]",
                                        "Off hand: 1 × [Shield]")) {
                            if (chat.stream()
                                    .noneMatch(line -> line.getString().equals(expected))) {
                                throw new AssertionError(
                                        "Inventory Stats omitted " + expected + "; got " + chat);
                            }
                        }
                    });
            context.getInput().pressKey(options -> options.keyChat);
            context.waitTicks(60);
            context.takeScreenshot("inventory-stats-armour");
        } finally {
            context.runOnClient(
                    client -> {
                        client.gui.setScreen(null);
                        key.setKey(InputConstants.getKey(previousKey));
                        KeyMapping.resetMapping();
                        client.gui.hud.getChat().setVisibleMessageFilter(message -> true);
                    });
        }
    }

    private static void exerciseFullbright(
            final ClientGameTestContext context,
            final net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext
                    server) {
        context.getInput().pressKey(options -> options.keyUse);
        context.getInput().pressKey(options -> options.keyHotbarSlots[0]);
        context.waitTicks(5);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    for (BlockPos pos : BlockPos.betweenClosed(37, -53, -3, 43, -47, 3)) {
                        final boolean wall =
                                pos.getX() == 37
                                        || pos.getX() == 43
                                        || pos.getY() == -53
                                        || pos.getY() == -47
                                        || pos.getZ() == -3
                                        || pos.getZ() == 3;
                        player.level()
                                .setBlockAndUpdate(
                                        pos,
                                        wall
                                                ? Blocks.STONE.defaultBlockState()
                                                : Blocks.AIR.defaultBlockState());
                    }
                    player.teleportTo(40.5, -52, 0.5);
                    player.setYRot(0);
                    player.setXRot(0);
                });
        context.waitTicks(60);
        final float original =
                context.computeOnClient(
                        client -> ConfigUtils.getConfig().qualityOfLifeConfig.fullbright);
        final boolean[] overlays =
                context.computeOnClient(
                        client -> {
                            final ModConfig config = ConfigUtils.getConfig();
                            final boolean[] originalOverlays = {
                                config.reachHudConfig.coreSettings.enabled,
                                config.waypointConfig.showInWorld
                            };
                            // Measure the stone wall, not Reach HUD text or a waypoint label over
                            // the sampled pixels.
                            config.reachHudConfig.coreSettings.enabled = false;
                            config.waypointConfig.showInWorld = false;
                            return originalOverlays;
                        });
        try {
            final double[] brightness = new double[3];
            final int[] amounts = {0, 1, -1};
            for (int index = 0; index < amounts.length; index++) {
                final int amount = amounts[index];
                ClientGameTestRecorder.showStep(
                        context,
                        "fullbright-" + amount,
                        "Fullbright " + amount,
                        "A sealed, unlit stone room shows actual terrain lighting: normal at 0, fully lit at 1, black at -1.");
                runClientCommand(context, "fullbright " + amount);
                context.waitTicks(80);
                brightness[index] =
                        centreBrightness(context.takeScreenshot("fullbright-" + amount));
            }
            if (brightness[1] < brightness[0] + 30 || brightness[2] > brightness[1] / 4) {
                throw new AssertionError(
                        "Fullbright did not change terrain lighting: "
                                + java.util.Arrays.toString(brightness));
            }
        } finally {
            context.runOnClient(
                    client -> {
                        ConfigUtils.getConfig().qualityOfLifeConfig.fullbright = original;
                        ConfigUtils.getConfig().reachHudConfig.coreSettings.enabled = overlays[0];
                        ConfigUtils.getConfig().waypointConfig.showInWorld = overlays[1];
                        ConfigUtils.saveConfig();
                    });
        }
    }

    private static void assertWorldCentreBeamStopsAtGround(final Path screenshot) {
        try {
            final var image = ImageIO.read(screenshot.toFile());
            final int width = image.getWidth();
            final int height = image.getHeight();
            final int expectedX = (int) Math.round(width * WORLD_CENTRE_SCREEN_X_RATIO);
            final int searchRadius =
                    Math.max(
                            WORLD_CENTRE_MIN_SEARCH_RADIUS_PX,
                            width / WORLD_CENTRE_SEARCH_RADIUS_DIVISOR);
            final int aboveGroundY = (int) Math.round(height * WORLD_CENTRE_ABOVE_GROUND_Y_RATIO);
            final int belowGroundY = (int) Math.round(height * WORLD_CENTRE_BELOW_GROUND_Y_RATIO);
            int beamX = expectedX;
            int brightestLuminance = -1;
            for (int x = Math.max(0, expectedX - searchRadius);
                    x <= Math.min(width - 1, expectedX + searchRadius);
                    x++) {
                final int pixel = image.getRGB(x, aboveGroundY);
                final int luminance = ((pixel >> 16) & 255) + ((pixel >> 8) & 255) + (pixel & 255);
                if (luminance > brightestLuminance) {
                    brightestLuminance = luminance;
                    beamX = x;
                }
            }
            final int abovePixel = image.getRGB(beamX, aboveGroundY);
            final int aboveRed = (abovePixel >> 16) & 255;
            final int aboveGreen = (abovePixel >> 8) & 255;
            final int aboveBlue = abovePixel & 255;
            if (aboveRed < WORLD_CENTRE_BEAM_MIN_CHANNEL
                    || aboveGreen < WORLD_CENTRE_BEAM_MIN_CHANNEL
                    || aboveBlue < WORLD_CENTRE_BEAM_MIN_CHANNEL) {
                throw new AssertionError(
                        "Expected the World Centre beam above ground at ("
                                + beamX
                                + ", "
                                + aboveGroundY
                                + "), got RGB("
                                + aboveRed
                                + ", "
                                + aboveGreen
                                + ", "
                                + aboveBlue
                                + ") in "
                                + screenshot);
            }
            final int belowPixel = image.getRGB(beamX, belowGroundY);
            final int belowRed = (belowPixel >> 16) & 255;
            final int belowGreen = (belowPixel >> 8) & 255;
            final int belowBlue = belowPixel & 255;
            if (belowRed > WORLD_CENTRE_GRASS_MAX_RED_OR_BLUE
                    || belowBlue > WORLD_CENTRE_GRASS_MAX_RED_OR_BLUE) {
                throw new AssertionError(
                        "World Centre beam poked through foreground grass at ("
                                + beamX
                                + ", "
                                + belowGroundY
                                + ") with RGB("
                                + belowRed
                                + ", "
                                + belowGreen
                                + ", "
                                + belowBlue
                                + ") in "
                                + screenshot);
            }
        } catch (IOException exception) {
            throw new AssertionError(
                    "Could not read waypoints screenshot " + screenshot, exception);
        }
    }

    private static double centreBrightness(final Path screenshot) {
        try {
            final var image = ImageIO.read(screenshot.toFile());
            long total = 0;
            for (int y = image.getHeight() / 2 + 20; y < image.getHeight() / 2 + 70; y++) {
                for (int x = image.getWidth() / 2 + 20; x < image.getWidth() / 2 + 70; x++) {
                    final int pixel = image.getRGB(x, y);
                    total += ((pixel >> 16) & 255) + ((pixel >> 8) & 255) + (pixel & 255);
                }
            }
            return total / 7500.0;
        } catch (IOException exception) {
            throw new AssertionError("Could not read lighting screenshot " + screenshot, exception);
        }
    }

    private static void assertTooltipHighlighting(final Minecraft client) {
        final var registry = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final var mending = registry.getOrThrow(enchantmentKey("minecraft:mending"));
        final var efficiency = registry.getOrThrow(enchantmentKey("minecraft:efficiency"));
        final var config = ConfigUtils.getConfig().enchantInfoConfig;
        final boolean original = config.highlightMaxLevelEnchants;
        try {
            final ItemStack pickaxe = client.player.getMainHandItem();
            final List<Component> lines =
                    new java.util.ArrayList<>(
                            List.of(
                                    pickaxe.getHoverName(),
                                    Enchantment.getFullname(efficiency, 3),
                                    Enchantment.getFullname(mending, 1),
                                    Component.literal("Mending lore")));
            config.highlightMaxLevelEnchants = false;
            ModTooltipEvents.onItemTooltip(pickaxe, lines);
            if (lines.get(2).getStyle().isBold()) {
                throw new AssertionError("Disabled tooltip highlighting still bolded Mending.");
            }
            config.highlightMaxLevelEnchants = true;
            ModTooltipEvents.onItemTooltip(pickaxe, lines);
            if (!lines.get(2).getStyle().isBold()
                    || lines.get(0).getStyle().isBold()
                    || lines.get(1).getStyle().isBold()
                    || lines.get(3).getStyle().isBold()) {
                throw new AssertionError("Tooltip highlighting changed the wrong item lines.");
            }
            final ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            final ItemEnchantments.Mutable stored =
                    new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            stored.set(mending, 1);
            book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
            final List<Component> bookLines =
                    new java.util.ArrayList<>(
                            List.of(book.getHoverName(), Enchantment.getFullname(mending, 1)));
            ModTooltipEvents.onItemTooltip(book, bookLines);
            if (!bookLines.get(1).getStyle().isBold()) {
                throw new AssertionError("Stored enchantments in books were not highlighted.");
            }
        } finally {
            config.highlightMaxLevelEnchants = original;
        }
    }

    private static void exerciseWaypointCommands(final ClientGameTestContext context) {
        if (!ClientGameTestRecordingSession.isEnabled()) {
            assertWaypointEditSurvivesResize(context);
        }
        ClientGameTestRecorder.showStep(
                context,
                "waypoint-commands",
                "Waypoint command persistence",
                "A quoted name and explicit coordinates are saved, a case-insensitive duplicate is rejected, and removal updates the file.");
        final Set<Component> chat = new LinkedHashSet<>();
        context.runOnClient(
                client ->
                        client.gui
                                .hud
                                .getChat()
                                .setVisibleMessageFilter(
                                        message -> {
                                            chat.add(message.content());
                                            return true;
                                        }));
        try {
            commandAndCheck(
                    context,
                    chat,
                    "waypoints add \"Quoted Base\" 1 -60 3",
                    "[BrainageHUD] Created waypoint Quoted Base at 1, -60, 3.");
            context.runOnClient(
                    client -> {
                        assertSavedWaypoint(client, "Quoted Base", true);
                        assertAnotherServerHasNoWaypoints(client);
                        forgetLoadedWaypoints();
                    });
            commandAndCheck(
                    context,
                    chat,
                    "waypoints add \"quoted base\"",
                    "[BrainageHUD] A waypoint called \"quoted base\" already exists.");
            commandAndCheck(
                    context,
                    chat,
                    "waypoints add Incomplete 1 2",
                    "[BrainageHUD] Usage: /waypoints add <name> [<x> <y> <z>]");
            context.runOnClient(client -> assertSavedWaypoint(client, "Incomplete", false));
            commandAndCheck(
                    context,
                    chat,
                    "waypoints remove \"QUOTED BASE\"",
                    "[BrainageHUD] Removed waypoint Quoted Base.");
            context.runOnClient(client -> assertSavedWaypoint(client, "Quoted Base", false));
            commandAndCheck(
                    context,
                    chat,
                    "waypoints remove \"Quoted Base\"",
                    "[BrainageHUD] There is no waypoint called \"Quoted Base\".");
        } finally {
            context.runOnClient(
                    client -> client.gui.hud.getChat().setVisibleMessageFilter(message -> true));
        }
    }

    private static void assertAnotherServerHasNoWaypoints(final Minecraft client) {
        final ServerData server = client.getCurrentServer();
        final String address = server.ip;
        server.ip = "elsewhere.example";
        try {
            if (!WaypointStore.current().orElseThrow().isEmpty()) {
                throw new AssertionError("Expected another server to have waypoints of its own.");
            }
        } finally {
            server.ip = address;
        }
    }

    /** As after a restart: the next use reads the file again. */
    private static void forgetLoadedWaypoints() {
        try {
            final Field worlds = WaypointStore.class.getDeclaredField("worlds");
            worlds.setAccessible(true);
            worlds.set(null, null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not forget the loaded waypoints", exception);
        }
    }

    private static void assertSavedWaypoint(
            final Minecraft client, final String name, final boolean present) {
        final Path file =
                client.gameDirectory.toPath().resolve("config/brainagehud/waypoints.json");
        try {
            final var saved =
                    com.google.gson.JsonParser.parseString(Files.readString(file))
                            .getAsJsonObject()
                            .getAsJsonArray(WaypointStore.currentWorldKey().orElseThrow());
            boolean found = false;
            for (var entry : saved) {
                final var waypoint = entry.getAsJsonObject();
                if (waypoint.get("name").getAsString().equals(name)) {
                    found = true;
                    if (waypoint.get("x").getAsInt() != 1
                            || waypoint.get("y").getAsInt() != -60
                            || waypoint.get("z").getAsInt() != 3) {
                        throw new AssertionError(
                                "Saved waypoint has the wrong position: " + waypoint);
                    }
                }
            }
            if (found != present) {
                throw new AssertionError(
                        "Saved waypoint presence was " + found + ", expected " + present);
            }
        } catch (IOException exception) {
            throw new AssertionError("Cannot read saved waypoints", exception);
        }
    }

    private static void assertWaypointEditSurvivesResize(final ClientGameTestContext context) {
        final int[] original =
                context.computeOnClient(
                        client ->
                                new int[] {
                                    client.getWindow().getWidth(), client.getWindow().getHeight()
                                });
        final List<String> values = List.of("Unsubmitted Base", "123", "bad input", "-456");
        context.runOnClient(
                client -> {
                    client.gui.setScreen(new WaypointEditScreen(null, null));
                    final var boxes =
                            client.gui.screen().children().stream()
                                    .filter(EditBox.class::isInstance)
                                    .map(EditBox.class::cast)
                                    .toList();
                    for (int index = 0; index < values.size(); index++) {
                        boxes.get(index).setValue(values.get(index));
                    }
                });
        try {
            context.getInput().resizeWindow(original[0] + 80, original[1] + 40);
            context.waitTicks(2);
            context.runOnClient(
                    client -> {
                        final var boxes =
                                client.gui.screen().children().stream()
                                        .filter(EditBox.class::isInstance)
                                        .map(EditBox.class::cast)
                                        .toList();
                        if (!boxes.stream().map(EditBox::getValue).toList().equals(values)) {
                            throw new AssertionError(
                                    "Resizing discarded unsubmitted waypoint edits.");
                        }
                        boxes.getFirst().setValue("");
                    });
            context.getInput().resizeWindow(original[0], original[1]);
            context.waitTicks(2);
            context.runOnClient(
                    client -> {
                        final var boxes =
                                client.gui.screen().children().stream()
                                        .filter(EditBox.class::isInstance)
                                        .map(EditBox.class::cast)
                                        .toList();
                        if (!boxes.stream()
                                .map(EditBox::getValue)
                                .toList()
                                .equals(List.of("", "123", "bad input", "-456"))) {
                            throw new AssertionError(
                                    "Resizing replaced an intentionally blank waypoint name.");
                        }
                    });
        } finally {
            context.runOnClient(client -> client.gui.setScreen(null));
            context.getInput().resizeWindow(original[0], original[1]);
        }
    }

    private static void preparePlayer(final ServerPlayer player) {
        player.getInventory().clearContent();
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.enchant(enchantments.getOrThrow(enchantmentKey("minecraft:efficiency")), 3);
        pickaxe.enchant(enchantments.getOrThrow(enchantmentKey("minecraft:unbreaking")), 3);
        pickaxe.enchant(enchantments.getOrThrow(enchantmentKey("minecraft:mending")), 1);
        player.getInventory().setItem(0, pickaxe);
        player.getInventory().setSelectedSlot(0);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.getInventory().setItem(1, new ItemStack(Items.FISHING_ROD));
        player.getInventory().setItem(2, new ItemStack(Items.ARROW, 64));
        player.getInventory().setItem(20, new ItemStack(Items.ARROW, 32));
        player.getInventory().setItem(3, new ItemStack(Items.ENDER_PEARL, 16));
        player.getInventory().setItem(4, new ItemStack(Items.BREAD, 12));
        player.getInventory().setItem(21, new ItemStack(Items.COOKED_BEEF, 5));
        // a pool wide and deep enough for open water wherever the cast lands: its water surface is
        // the flat world's grass layer, south of the player who faces south
        for (BlockPos pos : BlockPos.betweenClosed(4, -62, -7, 20, -61, 16)) {
            player.level().setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }
        player.teleportTo(12.5D, -60.0D, -8.5D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.setOnGround(true);
    }

    private static ShowcaseConfigSnapshot configureAndAssertShowcase() {
        if (!BrainageHUD.isInitialized()) {
            throw new AssertionError(
                    "Expected BrainageHUD's client initializer to register every HUD before recording.");
        }

        final ShowcaseConfigSnapshot snapshot = new ShowcaseConfigSnapshot(ConfigUtils.getConfig());
        try {
            final ModConfig config = snapshot.config;
            config.positionHudConfig.coreSettings.enabled = true;
            config.positionHudConfig.showPosition = true;
            config.positionHudConfig.showChunkPosition = true;
            config.positionHudConfig.cCounter = true;
            config.positionHudConfig.eCounter = true;
            config.positionHudConfig.showDirection = true;
            config.positionHudConfig.showRotation = true;
            config.performanceHudConfig.coreSettings.enabled = true;
            config.networkHudConfig.coreSettings.enabled = true;
            config.reachHudConfig.coreSettings.enabled = true;
            config.toggleSprintHudConfig.coreSettings.enabled = true;
            config.armourInfoHudConfig.coreSettings.enabled = true;
            config.armourInfoHudConfig.showArmour = true;
            config.armourInfoHudConfig.showMainHand = true;
            config.armourInfoHudConfig.showItemNames = true;
            config.keystrokesHudConfig.coreSettings.enabled = true;
            config.keystrokesHudConfig.showWasd = true;
            config.keystrokesHudConfig.showSpace = true;
            config.keystrokesHudConfig.showMouseButtons = true;
            config.fishingHudConfig.coreSettings.enabled = true;
            config.motionHudConfig.coreSettings.enabled = true;
            config.entityHudConfig.coreSettings.enabled = true;
            config.projectileHudConfig.coreSettings.enabled = true;
            config.projectileHudConfig.showSlotCounts = true;
            config.foodHudConfig.coreSettings.enabled = true;
            config.waypointConfig.showInWorld = true;
            config.statusEffectHudConfig.coreSettings.enabled = true;
            config.statusEffectHudConfig.showDurations = true;
            config.statusEffectHudConfig.hideVanillaStatusEffects = true;
            libraryConfig().showVanillaStatusEffects = true;
            config.waypointConfig.showWorldCentre = true;
            config.qualityOfLifeConfig.fullbright = 0;
            config.foodHudConfig.showSlotCounts = false;
            // Leave the recorder's top-right title card clear without hiding any showcased element.
            config.dateTimeHudConfig.coreSettings.elementAnchor = EnumElementAnchor.TOP_LEFT;
            config.dateTimeHudConfig.coreSettings.x = 150;
            config.dateTimeHudConfig.coreSettings.y = 85;
            config.entityHudConfig.coreSettings.elementAnchor = EnumElementAnchor.TOP_LEFT;
            config.entityHudConfig.coreSettings.x = 5;
            config.entityHudConfig.coreSettings.y = 195;
            config.motionHudConfig.coreSettings.elementAnchor = EnumElementAnchor.TOP_LEFT;
            config.motionHudConfig.coreSettings.x = 5;
            config.motionHudConfig.coreSettings.y = 265;
            config.keystrokesHudConfig.coreSettings.y = 130;

            assertPositionHudShowsFixture();
            return snapshot;
        } catch (RuntimeException | Error exception) {
            snapshot.restore();
            throw exception;
        }
    }

    private record HudPlacement(CoreSettings settings, int x, int y, EnumElementAnchor anchor) {
        private HudPlacement(final CoreSettings settings) {
            this(settings, settings.x, settings.y, settings.elementAnchor);
        }

        private void restore() {
            this.settings.x = this.x;
            this.settings.y = this.y;
            this.settings.elementAnchor = this.anchor;
        }
    }

    private static final class ShowcaseConfigSnapshot {
        private final ModConfig config;
        private final List<HudPlacement> placements;
        private final boolean positionEnabled;
        private final boolean showPosition;
        private final boolean showChunkPosition;
        private final boolean cCounter;
        private final boolean eCounter;
        private final boolean showDirection;
        private final boolean showRotation;
        private final boolean performanceEnabled;
        private final boolean networkEnabled;
        private final boolean reachEnabled;
        private final boolean toggleSprintEnabled;
        private final boolean armourInfoEnabled;
        private final boolean showArmour;
        private final boolean showMainHand;
        private final boolean showItemNames;
        private final boolean keystrokesEnabled;
        private final boolean showWasd;
        private final boolean showSpace;
        private final boolean showMouseButtons;
        private final boolean fishingEnabled;
        private final boolean motionEnabled;
        private final boolean entityEnabled;
        private final boolean projectileEnabled;
        private final boolean projectileSlotCounts;
        private final boolean foodEnabled;
        private final boolean waypointEnabled;
        private final boolean statusEnabled;
        private final boolean statusDurations;
        private final boolean hideVanillaEffects;
        private final boolean showVanillaEffects;
        private final boolean worldCentre;
        private final float fullbright;
        private final boolean foodSlotCounts;

        private ShowcaseConfigSnapshot(final ModConfig config) {
            this.config = config;
            this.placements =
                    List.of(
                            new HudPlacement(config.dateTimeHudConfig.coreSettings),
                            new HudPlacement(config.entityHudConfig.coreSettings),
                            new HudPlacement(config.motionHudConfig.coreSettings),
                            new HudPlacement(config.keystrokesHudConfig.coreSettings));
            this.positionEnabled = config.positionHudConfig.coreSettings.enabled;
            this.showPosition = config.positionHudConfig.showPosition;
            this.showChunkPosition = config.positionHudConfig.showChunkPosition;
            this.cCounter = config.positionHudConfig.cCounter;
            this.eCounter = config.positionHudConfig.eCounter;
            this.showDirection = config.positionHudConfig.showDirection;
            this.showRotation = config.positionHudConfig.showRotation;
            this.performanceEnabled = config.performanceHudConfig.coreSettings.enabled;
            this.networkEnabled = config.networkHudConfig.coreSettings.enabled;
            this.reachEnabled = config.reachHudConfig.coreSettings.enabled;
            this.toggleSprintEnabled = config.toggleSprintHudConfig.coreSettings.enabled;
            this.armourInfoEnabled = config.armourInfoHudConfig.coreSettings.enabled;
            this.showArmour = config.armourInfoHudConfig.showArmour;
            this.showMainHand = config.armourInfoHudConfig.showMainHand;
            this.showItemNames = config.armourInfoHudConfig.showItemNames;
            this.keystrokesEnabled = config.keystrokesHudConfig.coreSettings.enabled;
            this.showWasd = config.keystrokesHudConfig.showWasd;
            this.showSpace = config.keystrokesHudConfig.showSpace;
            this.showMouseButtons = config.keystrokesHudConfig.showMouseButtons;
            this.fishingEnabled = config.fishingHudConfig.coreSettings.enabled;
            this.motionEnabled = config.motionHudConfig.coreSettings.enabled;
            this.entityEnabled = config.entityHudConfig.coreSettings.enabled;
            this.projectileEnabled = config.projectileHudConfig.coreSettings.enabled;
            this.projectileSlotCounts = config.projectileHudConfig.showSlotCounts;
            this.foodEnabled = config.foodHudConfig.coreSettings.enabled;
            this.waypointEnabled = config.waypointConfig.showInWorld;
            this.statusEnabled = config.statusEffectHudConfig.coreSettings.enabled;
            this.statusDurations = config.statusEffectHudConfig.showDurations;
            this.hideVanillaEffects = config.statusEffectHudConfig.hideVanillaStatusEffects;
            this.showVanillaEffects = libraryConfig().showVanillaStatusEffects;
            this.worldCentre = config.waypointConfig.showWorldCentre;
            this.fullbright = config.qualityOfLifeConfig.fullbright;
            this.foodSlotCounts = config.foodHudConfig.showSlotCounts;
        }

        private void restore() {
            this.config.positionHudConfig.coreSettings.enabled = this.positionEnabled;
            this.config.positionHudConfig.showPosition = this.showPosition;
            this.config.positionHudConfig.showChunkPosition = this.showChunkPosition;
            this.config.positionHudConfig.cCounter = this.cCounter;
            this.config.positionHudConfig.eCounter = this.eCounter;
            this.config.positionHudConfig.showDirection = this.showDirection;
            this.config.positionHudConfig.showRotation = this.showRotation;
            this.config.performanceHudConfig.coreSettings.enabled = this.performanceEnabled;
            this.config.networkHudConfig.coreSettings.enabled = this.networkEnabled;
            this.config.reachHudConfig.coreSettings.enabled = this.reachEnabled;
            this.config.toggleSprintHudConfig.coreSettings.enabled = this.toggleSprintEnabled;
            this.config.armourInfoHudConfig.coreSettings.enabled = this.armourInfoEnabled;
            this.config.armourInfoHudConfig.showArmour = this.showArmour;
            this.config.armourInfoHudConfig.showMainHand = this.showMainHand;
            this.config.armourInfoHudConfig.showItemNames = this.showItemNames;
            this.config.keystrokesHudConfig.coreSettings.enabled = this.keystrokesEnabled;
            this.config.keystrokesHudConfig.showWasd = this.showWasd;
            this.config.keystrokesHudConfig.showSpace = this.showSpace;
            this.config.keystrokesHudConfig.showMouseButtons = this.showMouseButtons;
            this.config.fishingHudConfig.coreSettings.enabled = this.fishingEnabled;
            this.config.motionHudConfig.coreSettings.enabled = this.motionEnabled;
            this.config.entityHudConfig.coreSettings.enabled = this.entityEnabled;
            this.config.projectileHudConfig.coreSettings.enabled = this.projectileEnabled;
            this.config.projectileHudConfig.showSlotCounts = this.projectileSlotCounts;
            this.config.foodHudConfig.coreSettings.enabled = this.foodEnabled;
            this.config.waypointConfig.showInWorld = this.waypointEnabled;
            this.config.statusEffectHudConfig.coreSettings.enabled = this.statusEnabled;
            this.config.statusEffectHudConfig.showDurations = this.statusDurations;
            this.config.statusEffectHudConfig.hideVanillaStatusEffects = this.hideVanillaEffects;
            libraryConfig().showVanillaStatusEffects = this.showVanillaEffects;
            this.config.waypointConfig.showWorldCentre = this.worldCentre;
            this.config.qualityOfLifeConfig.fullbright = this.fullbright;
            this.config.foodHudConfig.showSlotCounts = this.foodSlotCounts;
            this.placements.forEach(HudPlacement::restore);
            ConfigUtils.saveConfig();
        }
    }

    private static void clickAt(final ClientGameTestContext context, final int x, final int y) {
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale + scale / 2.0D, y * scale + scale / 2.0D);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private static void clickButton(final ClientGameTestContext context, final String label) {
        final Button button = context.computeOnClient(client -> findButton(client, label));
        clickAt(
                context,
                button.getX() + button.getWidth() / 2,
                button.getY() + button.getHeight() / 2);
    }

    private static Button findButton(final Minecraft client, final String label) {
        return client.gui.screen().children().stream()
                .filter(
                        child ->
                                child instanceof Button button
                                        && button.getMessage().getString().equals(label))
                .map(Button.class::cast)
                .findFirst()
                .orElseThrow(
                        () ->
                                new AssertionError(
                                        "Expected a "
                                                + label
                                                + " button on "
                                                + client.gui.screen()
                                                + "."));
    }

    private static void assertButtons(
            final Minecraft client, final Map<String, Boolean> expectedActive) {
        expectedActive.forEach(
                (label, active) -> {
                    if (findButton(client, label).active != active) {
                        throw new AssertionError(
                                "Expected the "
                                        + label
                                        + " button to be "
                                        + (active ? "active" : "inactive")
                                        + ".");
                    }
                });
    }

    /**
     * The default keys by name (B, U, K, Numpad Minus, Inventory Stats unbound). Names, not the
     * code constants the mod uses, so a GLFW-era or otherwise wrong code fails here.
     */
    private static void assertDefaultKeys() {
        final Map<String, String> expected =
                Map.of(
                        "key.brainagehud.createWaypoint", "key.keyboard.b",
                        "key.brainagehud.manageWaypoints", "key.keyboard.u",
                        "key.brainagehud.toggleEnchantInfoCompact", "key.keyboard.k",
                        "key.brainagehud.openConfig", "key.keyboard.keypad.subtract",
                        "key.brainagehud.inventoryStats", "key.keyboard.unknown");
        expected.forEach(
                (name, keyName) -> {
                    final String actual = KeyMapping.get(name).getDefaultKey().getName();
                    if (!actual.equals(keyName)) {
                        throw new AssertionError(
                                name + " defaults to " + actual + ", expected " + keyName);
                    }
                });
    }

    private static void assertEditorKnowsEveryElement() {
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final int id = element.getElementConfig().getCoreSettings().elementId;
            if (!HudElementEditor.CORE_SETTINGS_ELEMENTS.containsKey(id)) {
                throw new AssertionError(
                        "Expected the element editor to know "
                                + element.getElementConfig().getCoreSettings().elementName
                                + " (ID "
                                + id
                                + ") after reloading the configs, but it only knows "
                                + HudElementEditor.CORE_SETTINGS_ELEMENTS.keySet()
                                + ".");
            }
        }
    }

    private static void writeUnreadableWaypoints() {
        try {
            Files.createDirectories(WAYPOINTS_FILE.getParent());
            Files.writeString(WAYPOINTS_FILE, UNREADABLE_WAYPOINTS);
            Files.deleteIfExists(KEPT_WAYPOINTS_FILE);
            forgetLoadedWaypoints();
        } catch (IOException exception) {
            throw new AssertionError("Could not write " + WAYPOINTS_FILE, exception);
        }
    }

    private static void assertUnreadableWaypointsKept() {
        try {
            if (!Files.exists(KEPT_WAYPOINTS_FILE)
                    || !Files.readString(KEPT_WAYPOINTS_FILE).equals(UNREADABLE_WAYPOINTS)) {
                throw new AssertionError(
                        "Expected a damaged waypoints file to be kept as " + KEPT_WAYPOINTS_FILE);
            }
        } catch (IOException exception) {
            throw new AssertionError("Could not read " + KEPT_WAYPOINTS_FILE, exception);
        }
    }

    private static void assertQuickWaypointCreated() {
        final List<Waypoint> waypoints =
                WaypointStore.current()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "Expected waypoints to be available in a world."));
        if (waypoints.size() != 1 || !waypoints.getFirst().name.equals("Waypoint 1")) {
            throw new AssertionError(
                    "Expected the Create Waypoint key to create \"Waypoint 1\", but the waypoints are "
                            + waypoints.stream().map(waypoint -> waypoint.name).toList()
                            + ".");
        }
        final BlockPos pos = waypoints.getFirst().pos();
        if (!pos.equals(new BlockPos(12, -60, -9))) {
            throw new AssertionError(
                    "Expected \"Waypoint 1\" where the player stands, at 12, -60, -9, but it is at "
                            + pos.toShortString()
                            + ".");
        }
    }

    /**
     * Runs a command as if typed in chat; Fabric runs client commands without sending them to the
     * server.
     */
    private static void runClientCommand(
            final ClientGameTestContext context, final String command) {
        context.runOnClient(client -> client.getConnection().sendCommand(command));
    }

    private static void assertChatMessage(
            final Set<Component> chat,
            final String expected,
            final String bodyStart,
            final ChatFormatting colour) {
        final Component message =
                chat.stream()
                        .filter(line -> line.getString().equals(expected))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "Expected the chat to show \""
                                                        + expected
                                                        + "\", but it shows "
                                                        + chat.stream()
                                                                .map(Component::getString)
                                                                .toList()
                                                        + "."));
        final TextColor[] bodyColour = new TextColor[1];
        message.visit(
                (style, text) -> {
                    if (text.startsWith(bodyStart)) {
                        bodyColour[0] = style.getColor();
                        return Optional.of(true);
                    }
                    return Optional.empty();
                },
                Style.EMPTY);
        if (!TextColor.fromLegacyFormat(colour).equals(bodyColour[0])) {
            throw new AssertionError(
                    "Expected \""
                            + expected
                            + "\" in "
                            + colour
                            + ", but its colour is "
                            + bodyColour[0]
                            + ".");
        }
    }

    private static void assertHudLines(
            final String hud, final List<Component> actual, final List<String> expected) {
        final List<String> lines = words(actual);
        if (!lines.equals(expected)) {
            throw new AssertionError(
                    "Expected the "
                            + hud
                            + " HUD to show "
                            + expected
                            + ", but got "
                            + lines
                            + ".");
        }
    }

    /** The lines without the spacing that keeps their numbers in fixed columns. */
    private static List<String> words(final List<Component> lines) {
        return lines.stream()
                .map(line -> line.getString().replaceAll("[\u2000-\u2008]", ""))
                .toList();
    }

    private static HudRendererLibConfig libraryConfig() {
        return io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig();
    }

    private static void assertFishingHudLines(final List<String> expected) {
        final List<String> lines = words(new FishingHud().getLines());
        if (!lines.equals(expected)) {
            throw new AssertionError(
                    "Expected the Fishing HUD to show " + expected + ", but got " + lines + ".");
        }
    }

    private static void assertPositionHudShowsFixture() {
        final List<String> lines = words(new PositionHud().getLines());
        final boolean hasPosition = lines.stream().anyMatch(line -> line.startsWith("X: 12.5"));
        final boolean hasCCounter = lines.stream().anyMatch(line -> line.startsWith("C: "));
        final boolean facesSouth = lines.stream().anyMatch(line -> line.startsWith("S (+Z)"));

        if (!hasPosition || !hasCCounter || !facesSouth) {
            throw new AssertionError(
                    "Expected Position HUD to show the fixture position, rendered-section C-counter and south-facing direction, but got "
                            + lines
                            + ".");
        }
    }

    private static int[] beginNetworkHudPingCheck() {
        final Minecraft client = Minecraft.getInstance();
        if (client.getDebugOverlay().showNetworkCharts()) {
            throw new AssertionError("Test setup: expected the debug network charts to be closed");
        }
        final NetworkHudConfig config = ConfigUtils.getConfig().networkHudConfig;
        final int[] saved = {config.showPing ? 1 : 0, config.updatePingTickInterval};
        config.showPing = true;
        config.updatePingTickInterval = 1;
        client.getDebugOverlay().getPingLogger().reset();
        return saved;
    }

    private static void endNetworkHudPingCheck(final int[] saved) {
        final Minecraft client = Minecraft.getInstance();
        final NetworkHudConfig config = ConfigUtils.getConfig().networkHudConfig;
        final int samples = client.getDebugOverlay().getPingLogger().size();
        client.getDebugOverlay().getPingLogger().reset();
        config.showPing = saved[0] != 0;
        config.updatePingTickInterval = saved[1];
        if (samples == 0) {
            throw new AssertionError(
                    "Expected pings to reach the debug ping logger while the Network HUD shows ping and the debug charts are closed");
        }
    }

    private static void assertToggleSprintHudShowsVanillaSprint() {
        final Minecraft client = Minecraft.getInstance();
        final boolean toggleSprint = client.options.toggleSprint().get();
        client.options.toggleSprint().set(false);
        client.player.setSprinting(true);
        client.options.keySprint.setDown(true);
        try {
            assertHudLines(
                    "Toggle Sprint",
                    new ToggleSprintHud().getLines(),
                    List.of("[Sprinting (Vanilla)]"));
        } finally {
            client.options.keySprint.setDown(false);
            client.player.setSprinting(false);
            client.options.toggleSprint().set(toggleSprint);
        }
    }

    private static void assertNetworkHudShowsServerTps() {
        // an idle local server ticks at its 20 TPS target; the lower bound allows for a slow CI
        // machine
        final double tps = shownTps();
        if (tps < 10.0D || tps > 20.0D) {
            throw new AssertionError(
                    "Expected the idle dedicated server to measure close to 20 TPS, but got "
                            + tps
                            + ".");
        }

        final TickRateManager target = Minecraft.getInstance().level.tickRateManager();
        final float original = target.tickrate();
        target.setTickRate(5.0F);
        try {
            if (shownTps() > 5.0D) {
                throw new AssertionError(
                        "Expected no more TPS than the server's tick rate of 5, but got "
                                + shownTps()
                                + ".");
            }
        } finally {
            target.setTickRate(original);
        }
    }

    private static double shownTps() {
        final List<String> lines = words(new NetworkHud().getLines());
        final String tpsLine =
                lines.stream()
                        .filter(line -> line.startsWith("TPS: "))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "Expected Network HUD to show TPS, but got "
                                                        + lines
                                                        + "."));
        try {
            return Double.parseDouble(tpsLine.substring("TPS: ".length()).replace(',', '.'));
        } catch (NumberFormatException exception) {
            throw new AssertionError(
                    "Expected a measured TPS after several server time reports, but got "
                            + lines
                            + ".",
                    exception);
        }
    }

    private static void assertAttackClicksCounted(final int expectedClicks) {
        final int clicks = ModClickEvents.getAttackClicksPerSecond();
        if (clicks != expectedClicks) {
            throw new AssertionError(
                    "Expected "
                            + expectedClicks
                            + " attack clicks in the last second, but counted "
                            + clicks
                            + ".");
        }
    }

    private static void assertEnchantInfoHudShowsHeldItem() {
        final List<String> lines =
                new EnchantInfoHud().getLines().stream().map(line -> line.getString()).toList();
        final boolean hasEfficiency =
                lines.stream().anyMatch(line -> line.startsWith("Efficiency"));
        // the header is its own line in the full format and the start of the missing line in the
        // compact one, which is the default
        final boolean hasMissingHeader =
                lines.stream()
                        .anyMatch(line -> line.equals("Missing:") || line.startsWith("Missing: "));
        final boolean hasConflictGroup =
                lines.stream()
                        .anyMatch(line -> line.contains("Silk Touch") && line.contains("Fortune"));

        if (!hasEfficiency || !hasMissingHeader || !hasConflictGroup) {
            throw new AssertionError(
                    "Expected Enchant Info HUD to show the held pickaxe's enchantments plus the ones missing from it, but got "
                            + lines
                            + ".");
        }
    }

    private static ResourceKey<Enchantment> enchantmentKey(final String enchantmentId) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(enchantmentId));
    }

    private static void assertStatusEffectHudHasNoBounds() {
        final CoreSettings settings = ConfigUtils.getConfig().statusEffectHudConfig.coreSettings;
        final ElementCorners corners =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
        if (corners.right != -1 || corners.bottom != -1) {
            throw new AssertionError(
                    "The Status Effect HUD kept its bounds after the last effect ended.");
        }
    }

    private static void exerciseWaypointDeleteKey(final ClientGameTestContext context) {
        ClientGameTestRecorder.showStep(
                context,
                "waypoint-delete-key",
                "Delete a waypoint",
                "The Delete key leaves the built-in World Centre alone and removes the selected waypoint.");
        context.getInput().pressKey(KeyMapping.get("key.brainagehud.manageWaypoints"));
        context.waitForScreen(WaypointsScreen.class);
        context.waitTicks(5);
        clickWaypointRow(context, 0);
        context.getInput().pressKey(InputConstants.KEY_DELETE);
        context.waitTicks(40);
        context.runOnClient(client -> assertButtons(client, Map.of("Hide", true)));
        assertWaypointNames(context, List.of("Waypoint 1"));

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        context.getInput().pressKey(KeyMapping.get("key.brainagehud.createWaypoint"));
        context.waitTicks(5);
        context.getInput().pressKey(KeyMapping.get("key.brainagehud.manageWaypoints"));
        context.waitForScreen(WaypointsScreen.class);
        context.waitTicks(20);
        assertWaypointNames(context, List.of("Waypoint 1", "Waypoint 2"));
        clickWaypointRow(context, 2);
        context.runOnClient(client -> assertButtons(client, Map.of("Delete", true)));
        context.getInput().pressKey(InputConstants.KEY_DELETE);
        context.waitTicks(40);
        context.runOnClient(client -> assertButtons(client, Map.of("Delete", false)));
        assertWaypointNames(context, List.of("Waypoint 1"));

        context.getInput().pressKey(InputConstants.KEY_DELETE);
        context.waitTicks(5);
        assertWaypointNames(context, List.of("Waypoint 1"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    private static void clickWaypointRow(final ClientGameTestContext context, final int row) {
        clickAt(
                context,
                context.computeOnClient(client -> client.getWindow().getGuiScaledWidth() / 2),
                WAYPOINT_LIST_TOP + WAYPOINT_ROW_HEIGHT * row + WAYPOINT_ROW_HEIGHT / 2);
    }

    private static void assertWaypointNames(
            final ClientGameTestContext context, final List<String> expected) {
        final List<String> names =
                context.computeOnClient(
                        client ->
                                WaypointStore.current().orElseThrow().stream()
                                        .map(waypoint -> waypoint.name)
                                        .toList());
        if (!names.equals(expected)) {
            throw new AssertionError(
                    "Expected the waypoints " + expected + ", but they are " + names + ".");
        }
    }
}
