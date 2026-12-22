package io.github.brainage04.brainagehud.recording;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.event.ModPacketEvents;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.ReachHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;
import java.util.SplittableRandom;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.SharedConstants;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Captures five 1920x1080 natural-world gallery screenshots for BrainageHUD with uncapped framerate
 * and settled server TPS so Performance and Network HUD readouts reflect live hardware rendering.
 */
@SuppressWarnings("UnstableApiUsage")
public final class BrainageHudNaturalGallery implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("BrainageHudNaturalGallery");

    private static final String OUTPUT_DIR_PROPERTY = "brainagehud.gallery.outputDir";
    private static final String MIN_FPS_PROPERTY = "brainagehud.gallery.minFps";
    private static final String MIN_TPS_PROPERTY = "brainagehud.gallery.minTps";
    private static final String WORLD_SEED = System.getProperty("gallery.seed");
    // Scouting tests the eight 45-degree headings; each shot then turns a few degrees off that
    // axis.
    private static final float SCENIC_YAW_OFFSET = 6.3F;
    private static final int RUNWAY_GRID_BLOCKS = 8;
    private static final float RUNWAY_YAW_OFFSET = -3.7F;
    private static final int SHORE_SEARCH_BLOCKS = 96;
    private static final float SHORE_YAW_OFFSET = 4.8F;
    private static final float SCENIC_PITCH = 7.4F;
    private static final float RUNWAY_PITCH = 4.6F;
    private static final float SHORE_PITCH = 15.3F;
    private static final float LEVEL_PITCH = 1.7F;
    private static final float AIM_JITTER_DEGREES = 0.4F;
    private static final int HUD_PRECISION = 100;
    private static final double SHEEP_DISTANCE = 2.8D;
    private static final float SHEEP_BODY_YAW_OFFSET = 143.6F;
    private static final float SHEEP_HEAD_YAW_OFFSET = 152.9F;
    private static final int SCREENSHOT_WIDTH = 1920;
    private static final int SCREENSHOT_HEIGHT = 1080;
    private static final int GALLERY_GUI_SCALE = 2;
    private static final int GALLERY_RENDER_DISTANCE = 32;
    private static final int GALLERY_SIMULATION_DISTANCE = 8;
    private static final int GALLERY_DAYTIME_TICKS = 6000;
    private static final int CHUNK_WINDOW_RADIUS = 8;
    private static final int CHUNK_WINDOW_TIMEOUT_TICKS = 600;
    private static final int RENDER_SETTLED_IDLE_TICKS = 10;
    private static final int RENDER_SETTLED_TIMEOUT_TICKS = 300;
    private static final int DEFAULT_MIN_FPS = 0;
    private static final double DEFAULT_MIN_TPS = 19.9D;
    private static final int TERRAIN_SETTLE_TICKS = 28 * SharedConstants.TICKS_PER_SECOND;
    private static final int FPS_POLL_ATTEMPTS = 25;
    private static final int FPS_POLL_STEP_TICKS = SharedConstants.TICKS_PER_SECOND;
    private static final int ITEM_LOG_FPS_WAIT_STEPS = 4;
    private static final int ITEM_LOG_FPS_STEP_TICKS = SharedConstants.TICKS_PER_SECOND / 2;
    private static final int SPRINT_CAPTURE_ATTEMPTS = 3;
    private static final int SPRINT_TICKS = 14;
    private static final double MIN_SPRINT_SPEED_BPS = 3.5D;

    private record Spot(BlockPos stand, float yaw, float pitch, BlockPos focus) {}

    private final Map<String, String> rejected = new LinkedHashMap<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (WORLD_SEED == null || WORLD_SEED.isBlank()) {
            throw new IllegalStateException(
                    "Missing gallery.seed: run with MMC gallery.init.gradle");
        }
        final Path outputDir = resolveOutputDir();
        final int minFps = parseNonNegativeIntProperty(MIN_FPS_PROPERTY, DEFAULT_MIN_FPS);
        final double minTps = parseNonNegativeDoubleProperty(MIN_TPS_PROPERTY, DEFAULT_MIN_TPS);

        context.runOnClient(
                client -> {
                    client.options.fullscreen().set(false);
                    client.options.enableVsync().set(false);
                    client.options.framerateLimit().set(Options.UNLIMITED_FRAMERATE_CUTOFF);
                    client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
                    client.options.pauseOnLostFocus = false;
                    client.getWindow().setWindowed(SCREENSHOT_WIDTH, SCREENSHOT_HEIGHT);
                    // film-setting: approved gallery GUI scale
                    client.options.guiScale().set(GALLERY_GUI_SCALE);
                    // film-setting: gallery preset render distance
                    client.options.renderDistance().set(GALLERY_RENDER_DISTANCE);
                    client.resizeGui();
                    System.setProperty("minecraftmodconventions.clientGameTest", "false");
                });
        context.getInput().resizeWindow(SCREENSHOT_WIDTH, SCREENSHOT_HEIGHT);

        final Properties properties = ClientGameTestServers.flatServerProperties();
        properties.setProperty("level-type", "minecraft:normal");
        properties.setProperty("level-seed", WORLD_SEED);
        properties.setProperty("generate-structures", "true");
        properties.setProperty("view-distance", Integer.toString(GALLERY_RENDER_DISTANCE));
        properties.setProperty(
                "simulation-distance", Integer.toString(GALLERY_SIMULATION_DISTANCE));
        properties.setProperty("max-tick-time", "-1");

        try (TestDedicatedServerContext server =
                context.worldBuilder()
                        .setUseConsistentSettings(false)
                        .adjustSettings(
                                state -> {
                                    final var normal =
                                            state.getSettings()
                                                    .worldgenLoadContext()
                                                    .lookupOrThrow(Registries.WORLD_PRESET)
                                                    .getOrThrow(WorldPresets.NORMAL);
                                    state.setWorldType(
                                            new WorldCreationUiState.WorldTypeEntry(normal));
                                    state.setSeed(WORLD_SEED);
                                    state.setGenerateStructures(true);
                                })
                        .createServer(properties)) {
            ClientGameTestServers.connectToDedicatedServer(
                    context, server, "BrainageHUD natural gallery");
            try {
                applyBaseHudConfig(context);
                final long actualSeed = server.computeOnServer(s -> s.overworld().getSeed());
                if (actualSeed != Long.parseLong(WORLD_SEED)) {
                    throw new IllegalStateException("Wrong gallery world seed: " + actualSeed);
                }
                ServiceLoader.load(FabricClientGameTest.class).stream()
                        .filter(
                                provider ->
                                        provider.type()
                                                .getName()
                                                .equals(
                                                        "io.github.brainage04.gallery.GalleryTerrain"))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Missing GalleryTerrain: run with MMC gallery.init.gradle"))
                        .get()
                        .runTest(context);
                this.captureOverview(context, server, outputDir, minFps, minTps);
                this.captureWaypointsSprinting(context, server, outputDir, minFps, minTps);
                this.captureFishingUnenchanted(context, server, outputDir, minFps, minTps);
                this.captureFishingMaxEnchanted(context, server, outputDir, minFps, minTps);
                this.capturePinkSheepPlains(context, server, outputDir, minFps, minTps);
                if (!this.rejected.isEmpty()) {
                    throw new AssertionError("Rejected gallery shots: " + this.rejected);
                }
            } finally {
                ClientGameTestServers.disconnectFromDedicatedServer(context);
            }
        }
    }

    private static Path resolveOutputDir() {
        final String configured = System.getProperty(OUTPUT_DIR_PROPERTY);
        if (configured == null || configured.isBlank()) {
            throw new IllegalStateException(
                    "Required system property '" + OUTPUT_DIR_PROPERTY + "' is not set.");
        }
        final Path dir = Path.of(configured).toAbsolutePath();
        try {
            Files.createDirectories(dir);
        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Failed to create gallery output directory: " + dir, exception);
        }
        return dir;
    }

    private static int parseNonNegativeIntProperty(final String key, final int defaultValue) {
        final String raw = System.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        final int value = Integer.parseInt(raw.trim());
        if (value < 0) {
            throw new IllegalArgumentException(key + " must be non-negative: " + value);
        }
        return value;
    }

    private static double parseNonNegativeDoubleProperty(
            final String key, final double defaultValue) {
        final String raw = System.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        final double value = Double.parseDouble(raw.trim());
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(key + " must be finite and non-negative: " + value);
        }
        return value;
    }

    private static void applyBaseHudConfig(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    final ModConfig config = ConfigUtils.getConfig();
                    config.positionHudConfig.coreSettings.enabled = true;
                    config.performanceHudConfig.coreSettings.enabled = true;
                    config.networkHudConfig.coreSettings.enabled = true;
                    config.statusEffectHudConfig.coreSettings.enabled = true;
                    config.statusEffectHudConfig.coreSettings.elementAnchor =
                            EnumElementAnchor.LEFT;
                    config.statusEffectHudConfig.coreSettings.x = 5;
                    config.statusEffectHudConfig.coreSettings.y = 0;
                    config.statusEffectHudConfig.hideVanillaStatusEffects = true;
                    config.toggleSprintHudConfig.coreSettings.enabled = true;
                    config.dateTimeHudConfig.coreSettings.enabled = true;
                    config.keystrokesHudConfig.coreSettings.enabled = true;
                    config.entityHudConfig.coreSettings.enabled = true;
                    config.motionHudConfig.coreSettings.enabled = true;
                    config.foodHudConfig.coreSettings.enabled = true;
                    config.projectileHudConfig.coreSettings.enabled = true;
                    config.armourInfoHudConfig.coreSettings.enabled = true;
                    config.armourInfoHudConfig.showMainHand = true;
                    config.armourInfoHudConfig.showItemNames = true;
                    config.enchantInfoHudConfig.coreSettings.enabled = true;
                    config.reachHudConfig.coreSettings.enabled = true;
                    config.fishingHudConfig.coreSettings.enabled = true;
                    config.itemLogHudConfig.coreSettings.enabled = true;
                    config.itemLogHudConfig.coreSettings.elementAnchor = EnumElementAnchor.RIGHT;
                    config.itemLogHudConfig.coreSettings.x = -5;
                    config.itemLogHudConfig.coreSettings.y = 65;
                    config.waypointConfig.showInWorld = false;
                    config.waypointConfig.showWorldCentre = false;
                });
    }

    private void settlePerformanceAndChunks(
            final ClientGameTestContext context,
            final String shotName,
            final int minFps,
            final double minTps) {
        ClientGameTestWaits.waitForChunkWindow(
                context, CHUNK_WINDOW_RADIUS, CHUNK_WINDOW_TIMEOUT_TICKS);
        ClientGameTestWaits.waitForRenderSettled(
                context, RENDER_SETTLED_IDLE_TICKS, RENDER_SETTLED_TIMEOUT_TICKS);
        context.waitTicks(TERRAIN_SETTLE_TICKS);

        double[] lastMetrics = null;
        for (int attempt = 0; attempt < FPS_POLL_ATTEMPTS; attempt++) {
            lastMetrics = readPerformanceMetrics(context);
            if (meetsPerformanceFloor(lastMetrics, minFps, minTps)) {
                break;
            }
            if (attempt + 1 < FPS_POLL_ATTEMPTS) {
                context.waitTicks(FPS_POLL_STEP_TICKS);
            }
        }

        LOGGER.info(
                "GALLERY_PERF[{}]: fps={} tps={} pingMs={}",
                shotName,
                (int) lastMetrics[0],
                String.format(Locale.ROOT, "%.1f", lastMetrics[1]),
                (long) lastMetrics[2]);

        this.checkPerformance(shotName, "settle", lastMetrics, minFps, minTps);
    }

    private static boolean meetsPerformanceFloor(
            final double[] metrics, final int minFps, final double minTps) {
        final boolean fpsOk = minFps == 0 || metrics[0] >= minFps;
        final boolean tpsOk =
                Double.isFinite(metrics[1]) && metrics[1] > 0.0D && metrics[1] >= minTps;
        return fpsOk && tpsOk;
    }

    private static void waitForCapturePerformance(
            final ClientGameTestContext context, final int minFps, final double minTps) {
        for (int step = 0; step < ITEM_LOG_FPS_WAIT_STEPS; step++) {
            if (meetsPerformanceFloor(readPerformanceMetrics(context), minFps, minTps)) {
                return;
            }
            context.waitTicks(ITEM_LOG_FPS_STEP_TICKS);
        }
    }

    private void checkPerformance(
            final String shotName,
            final String phase,
            final double[] metrics,
            final int minFps,
            final double minTps) {
        try {
            assertPerformanceMetrics(shotName, phase, metrics, minFps, minTps);
        } catch (AssertionError failure) {
            this.rejected.put(shotName, failure.getMessage());
        }
    }

    private static void assertPerformanceMetrics(
            final String shotName,
            final String phase,
            final double[] metrics,
            final int minFps,
            final double minTps) {
        if (minFps > 0 && metrics[0] < minFps) {
            throw new AssertionError(
                    "Shot "
                            + shotName
                            + " ("
                            + phase
                            + ") FPS below target: measured="
                            + (int) metrics[0]
                            + ", required>="
                            + minFps);
        }
        if (!Double.isFinite(metrics[1]) || metrics[1] <= 0.0D) {
            throw new AssertionError(
                    "Shot "
                            + shotName
                            + " ("
                            + phase
                            + ") TPS unavailable: measured="
                            + metrics[1]);
        }
        if (metrics[1] < minTps) {
            throw new AssertionError(
                    "Shot "
                            + shotName
                            + " ("
                            + phase
                            + ") TPS below target: measured="
                            + metrics[1]
                            + ", required>="
                            + minTps);
        }
    }

    private static double[] readPerformanceMetrics(final ClientGameTestContext context) {
        return context.computeOnClient(
                client -> {
                    final double fps = client.getFps();
                    final double tps =
                            ModPacketEvents.hasTps()
                                    ? Math.min(
                                            ModPacketEvents.getTps(),
                                            client.level != null
                                                    ? client.level.tickRateManager().tickrate()
                                                    : SharedConstants.TICKS_PER_SECOND)
                                    : -1.0D;
                    final double ping = ModPacketEvents.getPing();
                    return new double[] {fps, tps, ping};
                });
    }

    private void captureOverview(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Path outputDir,
            final int minFps,
            final double minTps) {
        final Spot[] spotRef = new Spot[1];
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    final ServerLevel level = player.level();
                    // film-setting: gallery scenes start at day, clear
                    prepareDayClear(minecraftServer);

                    final Spot spot =
                            findScenicDrySpot(
                                    level,
                                    Biomes.CHERRY_GROVE,
                                    new BlockPos(0, 80, 0),
                                    6400,
                                    false);
                    if (spot == null) {
                        throw new IllegalStateException("No Cherry Grove spot found");
                    }
                    spotRef[0] = spot;
                    placePlayer(player, spot);
                    player.setXRot(LEVEL_PITCH);

                    final var ench = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                    final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                    enchant(ench, sword, Enchantments.SHARPNESS, 4);
                    enchant(ench, sword, Enchantments.UNBREAKING, 3);
                    enchant(ench, sword, Enchantments.MENDING, 1);
                    sword.setDamageValue(214);

                    final ItemStack rod = enchantedRod(ench, 15, true);
                    final ItemStack bow = enchantedBow(ench, 34);

                    equipStandardHotbar(
                            player,
                            sword,
                            rod,
                            bow,
                            0,
                            12,
                            Items.COOKED_BEEF,
                            27,
                            3,
                            Items.COBBLESTONE,
                            43,
                            45,
                            0);
                    equipArmor(
                            player,
                            damaged(Items.DIAMOND_HELMET, 65),
                            damaged(Items.DIAMOND_CHESTPLATE, 57),
                            damaged(Items.IRON_LEGGINGS, 41),
                            damaged(Items.DIAMOND_BOOTS, 40));

                    player.setExperienceLevels(27);
                    player.experienceProgress = 0.65F;
                    player.setAbsorptionAmount(0.0F);
                    player.getFoodData().setFoodLevel(17);
                    player.removeAllEffects();
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.SPEED,
                                    SharedConstants.TICKS_PER_SECOND * 102,
                                    1,
                                    false,
                                    false,
                                    true));
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.REGENERATION,
                                    SharedConstants.TICKS_PER_SECOND * 38,
                                    0,
                                    false,
                                    false,
                                    true));
                });

        context.runOnClient(
                client -> {
                    ConfigUtils.getConfig().waypointConfig.showInWorld = false;
                    ConfigUtils.getConfig().itemLogHudConfig.coreSettings.enabled = true;
                    ModItemLogEvents.log().reset();
                    client.player.setYRot(spotRef[0].yaw());
                    client.player.setXRot(LEVEL_PITCH);
                    client.gui.hud.getChat().clearMessages(true);
                });
        this.settlePerformanceAndChunks(context, "01-hud-overview", minFps, minTps);

        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    player.setHealth(18.0F);
                    player.getInventory().setItem(12, new ItemStack(Items.DIAMOND, 4));
                    player.getInventory().setItem(13, new ItemStack(Items.IRON_ORE, 12));
                    player.getInventory().setItem(14, new ItemStack(Items.CHERRY_LOG, 16));
                    player.getInventory().getItem(4).shrink(1);
                });
        context.waitTicks(12);
        waitForCapturePerformance(context, minFps, minTps);
        context.runOnClient(
                client -> {
                    client.player.setYRot(spotRef[0].yaw());
                    client.player.setXRot(LEVEL_PITCH);
                    client.gui.hud.getChat().clearMessages(true);
                    client.gui.toastManager().clear();
                    assertNoHudOverlaps("01-hud-overview");
                });
        context.waitTicks(2);
        this.saveShot(context, outputDir, "01-hud-overview", minFps, minTps);
    }

    private void captureWaypointsSprinting(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Path outputDir,
            final int minFps,
            final double minTps) {
        final Spot[] spotRef = new Spot[1];
        final List<Waypoint> waypoints = new ArrayList<>();
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    final ServerLevel level = player.level();
                    // film-setting: gallery scenes start at day, clear
                    prepareDayClear(minecraftServer);

                    final Spot spot =
                            findRunwaySpot(level, Biomes.SAVANNA, new BlockPos(900, 70, 900), 6400);
                    if (spot == null) {
                        throw new IllegalStateException("No Savanna runway spot found");
                    }
                    spotRef[0] = spot;
                    placePlayer(player, spot);

                    final double rad = Math.toRadians(spot.yaw());
                    final double fx = -Math.sin(rad);
                    final double fz = Math.cos(rad);
                    final double rx = Math.cos(rad);
                    final double rz = Math.sin(rad);

                    waypoints.add(
                            surfaceWaypoint(
                                    level,
                                    "Savanna Outpost",
                                    spot.stand().getX() + (int) Math.round(fx * 34 - rx * 2),
                                    spot.stand().getZ() + (int) Math.round(fz * 34 - rz * 2),
                                    0xFF5555));
                    waypoints.add(
                            surfaceWaypoint(
                                    level,
                                    "Acacia Camp",
                                    spot.stand().getX() + (int) Math.round(fx * 74 - rx * 22),
                                    spot.stand().getZ() + (int) Math.round(fz * 74 - rz * 22),
                                    0xFFFFFF));
                    waypoints.add(
                            surfaceWaypoint(
                                    level,
                                    "Ridge Base",
                                    spot.stand().getX() + (int) Math.round(fx * 210 + rx * 58),
                                    spot.stand().getZ() + (int) Math.round(fz * 210 + rz * 58),
                                    0x55FFFF));

                    final var ench = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                    final ItemStack sword = new ItemStack(Items.IRON_SWORD);
                    enchant(ench, sword, Enchantments.SHARPNESS, 3);
                    enchant(ench, sword, Enchantments.UNBREAKING, 2);
                    sword.setDamageValue(84);

                    equipStandardHotbar(
                            player,
                            sword,
                            enchantedRod(ench, 22, false),
                            enchantedBow(ench, 71),
                            0,
                            7,
                            Items.BREAD,
                            19,
                            5,
                            Items.OAK_PLANKS,
                            56,
                            54,
                            0);
                    equipArmor(
                            player,
                            damaged(Items.IRON_HELMET, 39),
                            damaged(Items.DIAMOND_CHESTPLATE, 142),
                            damaged(Items.IRON_LEGGINGS, 64),
                            damaged(Items.IRON_BOOTS, 48));

                    player.setExperienceLevels(14);
                    player.experienceProgress = 0.30F;
                    player.getFoodData().setFoodLevel(19);
                    player.removeAllEffects();
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.SPEED,
                                    SharedConstants.TICKS_PER_SECOND * 135,
                                    0,
                                    false,
                                    false,
                                    true));
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.RESISTANCE,
                                    SharedConstants.TICKS_PER_SECOND * 48,
                                    0,
                                    false,
                                    false,
                                    true));
                });

        context.runOnClient(
                client -> {
                    ModItemLogEvents.log().reset();
                    ConfigUtils.getConfig().itemLogHudConfig.coreSettings.enabled = false;
                    ConfigUtils.getConfig().waypointConfig.showInWorld = true;
                    ConfigUtils.getConfig().waypointConfig.showWorldCentre = false;
                    ConfigUtils.getConfig().waypointConfig.alwaysShowNames = true;
                    final List<Waypoint> stored =
                            WaypointStore.current()
                                    .orElseThrow(
                                            () ->
                                                    new IllegalStateException(
                                                            "WaypointStore.current() was empty for"
                                                                    + " waypoint gallery shot"));
                    stored.clear();
                    stored.addAll(waypoints);
                    client.gui.hud.getChat().clearMessages(true);
                });
        this.settlePerformanceAndChunks(context, "02-waypoints-in-the-world", minFps, minTps);

        try {
            for (int attempt = 0; attempt < SPRINT_CAPTURE_ATTEMPTS; attempt++) {
                if (attempt > 0) {
                    server.runOnServer(
                            minecraftServer -> {
                                final ServerPlayer player =
                                        minecraftServer.getPlayerList().getPlayers().getFirst();
                                placePlayer(player, spotRef[0]);
                            });
                    this.settlePerformanceAndChunks(
                            context, "02-waypoints-in-the-world", minFps, minTps);
                }
                context.runOnClient(
                        client -> {
                            client.player.setYRot(spotRef[0].yaw());
                            client.player.setXRot(spotRef[0].pitch());
                            client.gui.hud.getChat().clearMessages(true);
                        });
                server.runOnServer(
                        minecraftServer -> {
                            final ServerPlayer player =
                                    minecraftServer.getPlayerList().getPlayers().getFirst();
                            player.setHealth(16.0F);
                            player.addEffect(
                                    new MobEffectInstance(
                                            MobEffects.ABSORPTION,
                                            SharedConstants.TICKS_PER_SECOND * 48));
                        });
                context.getInput().holdKey(options -> options.keyUp);
                context.getInput().holdKey(options -> options.keySprint);
                try {
                    context.waitTicks(SPRINT_TICKS);
                    final double[] perf = readPerformanceMetrics(context);
                    if (meetsPerformanceFloor(perf, minFps, minTps)
                            || attempt + 1 == SPRINT_CAPTURE_ATTEMPTS) {
                        context.runOnClient(
                                client -> {
                                    final double dx = client.player.getX() - client.player.xo;
                                    final double dz = client.player.getZ() - client.player.zo;
                                    final double speed =
                                            Math.hypot(dx, dz) * SharedConstants.TICKS_PER_SECOND;
                                    LOGGER.info("GALLERY_SPRINT_SPEED={}", speed);
                                    if (speed < MIN_SPRINT_SPEED_BPS) {
                                        throw new IllegalStateException(
                                                "Expected live sprinting speed >= "
                                                        + MIN_SPRINT_SPEED_BPS
                                                        + " m/s, got "
                                                        + speed);
                                    }
                                    client.gui.hud.getChat().clearMessages(true);
                                    client.gui.toastManager().clear();
                                    assertNoHudOverlaps("02-waypoints-in-the-world");
                                });
                        this.saveShot(
                                context, outputDir, "02-waypoints-in-the-world", minFps, minTps);
                        break;
                    }
                    LOGGER.info(
                            "Retrying 02-waypoints-in-the-world sprint after FPS/TPS dip:"
                                    + " fps={} tps={}",
                            (int) perf[0],
                            String.format(Locale.ROOT, "%.1f", perf[1]));
                } finally {
                    context.getInput().releaseKey(options -> options.keySprint);
                    context.getInput().releaseKey(options -> options.keyUp);
                }
            }
        } finally {
            context.runOnClient(
                    client -> {
                        WaypointStore.current().ifPresent(List::clear);
                        ConfigUtils.getConfig().waypointConfig.showInWorld = false;
                        ConfigUtils.getConfig().waypointConfig.alwaysShowNames = false;
                    });
        }
    }

    private void captureFishingUnenchanted(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Path outputDir,
            final int minFps,
            final double minTps) {
        final Spot[] spotRef = new Spot[1];
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    final ServerLevel level = player.level();
                    // film-setting: gallery scenes start at day, clear
                    prepareDayClear(minecraftServer);

                    final Spot spot =
                            findFishingShoreline(
                                    level, Biomes.RIVER, new BlockPos(-1200, 63, -1200), 6400);
                    if (spot == null) {
                        throw new IllegalStateException("No open-water River shoreline found");
                    }
                    spotRef[0] = spot;
                    placePlayer(player, spot);

                    final var ench = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                    final ItemStack sword = new ItemStack(Items.IRON_SWORD);
                    enchant(ench, sword, Enchantments.SHARPNESS, 2);
                    sword.setDamageValue(63);

                    final ItemStack unenchantedRod = damaged(Items.FISHING_ROD, 12);

                    equipStandardHotbar(
                            player,
                            sword,
                            unenchantedRod,
                            damaged(Items.BOW, 58),
                            1,
                            6,
                            Items.COOKED_BEEF,
                            14,
                            2,
                            Items.COBBLESTONE,
                            29,
                            28,
                            0);
                    equipArmor(
                            player,
                            damaged(Items.IRON_HELMET, 28),
                            damaged(Items.IRON_CHESTPLATE, 54),
                            damaged(Items.IRON_LEGGINGS, 37),
                            damaged(Items.IRON_BOOTS, 44));

                    player.setExperienceLevels(9);
                    player.experienceProgress = 0.82F;
                    player.setHealth(20.0F);
                    player.setAbsorptionAmount(0.0F);
                    player.getFoodData().setFoodLevel(15);
                    player.removeAllEffects();
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.NIGHT_VISION,
                                    SharedConstants.TICKS_PER_SECOND * 252,
                                    0,
                                    false,
                                    false,
                                    true));
                });

        context.runOnClient(
                client -> {
                    ModItemLogEvents.log().reset();
                    ConfigUtils.getConfig().itemLogHudConfig.coreSettings.enabled = false;
                    client.gui.hud.getChat().clearMessages(true);
                });
        this.settlePerformanceAndChunks(context, "03-fishing-hud-unenchanted", minFps, minTps);
        context.runOnClient(
                client -> {
                    client.player.setYRot(spotRef[0].yaw());
                    client.player.setXRot(spotRef[0].pitch());
                    client.gui.hud.getChat().clearMessages(true);
                });
        context.getInput().pressKey(options -> options.keyUse);
        waitForOpenWaterFishing(context, "Chances: Fish 85%, Treasure 5%, Junk 10%");
        waitForCapturePerformance(context, minFps, minTps);
        context.runOnClient(
                client -> {
                    client.gui.hud.getChat().clearMessages(true);
                    assertNoHudOverlaps("03-fishing-hud-unenchanted");
                });
        this.saveShot(context, outputDir, "03-fishing-hud-unenchanted", minFps, minTps);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
    }

    private void captureFishingMaxEnchanted(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Path outputDir,
            final int minFps,
            final double minTps) {
        final Spot[] spotRef = new Spot[1];
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    final ServerLevel level = player.level();
                    // film-setting: gallery scenes start at day, clear
                    prepareDayClear(minecraftServer);

                    final Spot spot =
                            findFishingShoreline(
                                    level, Biomes.BEACH, new BlockPos(1800, 63, -1400), 6400);
                    if (spot == null) {
                        throw new IllegalStateException("No open-water Beach shoreline found");
                    }
                    spotRef[0] = spot;
                    placePlayer(player, spot);

                    final var ench = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                    final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                    enchant(ench, sword, Enchantments.SHARPNESS, 5);
                    enchant(ench, sword, Enchantments.UNBREAKING, 3);
                    enchant(ench, sword, Enchantments.MENDING, 1);
                    sword.setDamageValue(96);

                    final ItemStack maxRod = enchantedRod(ench, 3, true);

                    equipStandardHotbar(
                            player,
                            sword,
                            maxRod,
                            enchantedBow(ench, 19),
                            1,
                            15,
                            Items.BREAD,
                            31,
                            6,
                            Items.COBBLED_DEEPSLATE,
                            61,
                            64,
                            18);
                    equipArmor(
                            player,
                            damaged(Items.DIAMOND_HELMET, 19),
                            damaged(Items.DIAMOND_CHESTPLATE, 44),
                            damaged(Items.DIAMOND_LEGGINGS, 31),
                            damaged(Items.DIAMOND_BOOTS, 25));

                    player.setExperienceLevels(42);
                    player.experienceProgress = 0.18F;
                    player.setHealth(20.0F);
                    player.setAbsorptionAmount(0.0F);
                    player.getFoodData().setFoodLevel(20);
                    player.removeAllEffects();
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.WATER_BREATHING,
                                    SharedConstants.TICKS_PER_SECOND * 318,
                                    0,
                                    false,
                                    false,
                                    true));
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.FIRE_RESISTANCE,
                                    SharedConstants.TICKS_PER_SECOND * 145,
                                    0,
                                    false,
                                    false,
                                    true));
                });

        context.runOnClient(
                client -> {
                    ModItemLogEvents.log().reset();
                    ConfigUtils.getConfig().itemLogHudConfig.coreSettings.enabled = false;
                    client.gui.hud.getChat().clearMessages(true);
                });
        this.settlePerformanceAndChunks(context, "04-fishing-hud-max-enchanted", minFps, minTps);
        context.runOnClient(
                client -> {
                    client.player.setYRot(spotRef[0].yaw());
                    client.player.setXRot(spotRef[0].pitch());
                    client.gui.hud.getChat().clearMessages(true);
                });
        context.getInput().pressKey(options -> options.keyUse);
        waitForOpenWaterFishing(context, "Chances: Fish 85%, Treasure 11%, Junk 4%");
        waitForCapturePerformance(context, minFps, minTps);
        context.runOnClient(
                client -> {
                    client.gui.hud.getChat().clearMessages(true);
                    assertNoHudOverlaps("04-fishing-hud-max-enchanted");
                });
        this.saveShot(context, outputDir, "04-fishing-hud-max-enchanted", minFps, minTps);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
    }

    private void capturePinkSheepPlains(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Path outputDir,
            final int minFps,
            final double minTps) {
        final float[] aimRef = new float[2];
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    final ServerLevel level = player.level();
                    // film-setting: gallery scenes start at day, clear
                    prepareDayClear(minecraftServer);

                    final Spot spot =
                            findScenicDrySpot(
                                    level,
                                    Biomes.PLAINS,
                                    new BlockPos(-1800, 64, 1600),
                                    6400,
                                    true);
                    if (spot == null) {
                        throw new IllegalStateException("No Plains spot found");
                    }
                    placePlayer(player, spot);

                    final double rad = Math.toRadians(spot.yaw());
                    final double fx = -Math.sin(rad);
                    final double fz = Math.cos(rad);
                    final double sx = spot.stand().getX() + 0.5D + fx * SHEEP_DISTANCE;
                    final double sz = spot.stand().getZ() + 0.5D + fz * SHEEP_DISTANCE;
                    final int sy =
                            level.getHeight(
                                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                    (int) Math.floor(sx),
                                    (int) Math.floor(sz));

                    final Sheep sheep = EntityTypes.SHEEP.create(level, EntitySpawnReason.COMMAND);
                    if (sheep == null) {
                        throw new IllegalStateException("Cannot create pink sheep");
                    }
                    sheep.setColor(DyeColor.PINK);
                    sheep.setPos(sx, sy, sz);
                    sheep.setYRot(spot.yaw() + SHEEP_BODY_YAW_OFFSET);
                    sheep.setYHeadRot(spot.yaw() + SHEEP_HEAD_YAW_OFFSET);
                    sheep.setNoAi(true);
                    level.addFreshEntity(sheep);

                    final Vec3 eye =
                            new Vec3(
                                    spot.stand().getX() + 0.5D,
                                    spot.stand().getY() + player.getEyeHeight(),
                                    spot.stand().getZ() + 0.5D);
                    final Vec3 target = new Vec3(sx, sy + 0.72D, sz);
                    final Vec3 delta = target.subtract(eye);
                    final double horiz = Math.hypot(delta.x, delta.z);
                    aimRef[0] = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
                    aimRef[1] = (float) Math.toDegrees(-Math.atan2(delta.y, horiz));
                    player.setYRot(aimRef[0]);
                    player.setXRot(aimRef[1]);

                    final var ench = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                    final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                    enchant(ench, sword, Enchantments.SHARPNESS, 5);
                    enchant(ench, sword, Enchantments.LOOTING, 3);
                    enchant(ench, sword, Enchantments.UNBREAKING, 3);
                    enchant(ench, sword, Enchantments.MENDING, 1);
                    sword.setDamageValue(219);

                    equipStandardHotbar(
                            player,
                            sword,
                            enchantedRod(ench, 18, true),
                            enchantedBow(ench, 42),
                            0,
                            11,
                            Items.COOKED_BEEF,
                            22,
                            4,
                            Items.OAK_PLANKS,
                            38,
                            49,
                            0);
                    equipArmor(
                            player,
                            damaged(Items.IRON_HELMET, 52),
                            damaged(Items.DIAMOND_CHESTPLATE, 88),
                            damaged(Items.DIAMOND_LEGGINGS, 73),
                            damaged(Items.IRON_BOOTS, 31));

                    player.setExperienceLevels(19);
                    player.experienceProgress = 0.52F;
                    player.setAbsorptionAmount(0.0F);
                    player.getFoodData().setFoodLevel(18);
                    player.removeAllEffects();
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.SPEED,
                                    SharedConstants.TICKS_PER_SECOND * 54,
                                    1,
                                    false,
                                    false,
                                    true));
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.JUMP_BOOST,
                                    SharedConstants.TICKS_PER_SECOND * 96,
                                    0,
                                    false,
                                    false,
                                    true));
                });

        context.runOnClient(
                client -> {
                    ModItemLogEvents.log().reset();
                    ConfigUtils.getConfig().itemLogHudConfig.coreSettings.enabled = false;
                    client.player.setYRot(aimRef[0]);
                    client.player.setXRot(aimRef[1]);
                    client.gui.hud.getChat().clearMessages(true);
                });
        this.settlePerformanceAndChunks(context, "05-pink-sheep-plains", minFps, minTps);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    player.setHealth(17.0F);
                });
        context.runOnClient(
                client -> {
                    client.player.setYRot(aimRef[0]);
                    client.player.setXRot(aimRef[1]);
                });
        context.waitTicks(6);
        waitForCapturePerformance(context, minFps, minTps);
        context.runOnClient(
                client -> {
                    final var reachLines = new ReachHud().getLines();
                    if (reachLines.isEmpty()
                            || !reachLines.getFirst().getString().contains("Sheep")) {
                        throw new IllegalStateException(
                                "Reach HUD not targeting pink sheep: " + reachLines);
                    }
                    client.gui.hud.getChat().clearMessages(true);
                    assertNoHudOverlaps("05-pink-sheep-plains");
                });
        this.saveShot(context, outputDir, "05-pink-sheep-plains", minFps, minTps);
    }

    private static void waitForOpenWaterFishing(
            final ClientGameTestContext context, final String expectedChances) {
        for (int attempt = 0; attempt < 15; attempt++) {
            context.waitTicks(10);
            final String summary =
                    context.computeOnClient(
                            client -> {
                                final var lines = new FishingHud().getLines();
                                final StringBuilder sb = new StringBuilder();
                                for (var c : lines) {
                                    if (!sb.isEmpty()) {
                                        sb.append(" | ");
                                    }
                                    sb.append(c.getString());
                                }
                                return sb.toString();
                            });
            if (summary.contains("Open water: yes")
                    && summary.contains("Treasure: possible")
                    && summary.contains(expectedChances)) {
                LOGGER.info("GALLERY_FISHING_OK: {}", summary);
                return;
            }
        }
        final String last =
                context.computeOnClient(client -> new FishingHud().getLines().toString());
        throw new IllegalStateException(
                "Fishing HUD did not reach expected state (" + expectedChances + "); got: " + last);
    }

    private static void assertNoHudOverlaps(final String label) {
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings s = element.getElementConfig().getCoreSettings();
            if (!s.enabled) {
                continue;
            }
            final var bounds = HudElementEditor.CORE_SETTINGS_ELEMENTS.get(s.elementId).corners;
            if (bounds.left < 0 || bounds.right <= bounds.left || bounds.bottom <= bounds.top) {
                continue;
            }
            for (var other : HudRenderer.REGISTERED_ELEMENTS) {
                final CoreSettings o = other.getElementConfig().getCoreSettings();
                if (!o.enabled || o.elementId == s.elementId) {
                    continue;
                }
                final var b = HudElementEditor.CORE_SETTINGS_ELEMENTS.get(o.elementId).corners;
                if (b.left < 0 || b.right <= b.left || b.bottom <= b.top) {
                    continue;
                }
                if (bounds.left < b.right
                        && bounds.right > b.left
                        && bounds.top < b.bottom
                        && bounds.bottom > b.top) {
                    throw new IllegalStateException(
                            "HUD overlap in "
                                    + label
                                    + ": "
                                    + s.elementName
                                    + " ["
                                    + bounds.left
                                    + ","
                                    + bounds.top
                                    + ","
                                    + bounds.right
                                    + ","
                                    + bounds.bottom
                                    + "] vs "
                                    + o.elementName
                                    + " ["
                                    + b.left
                                    + ","
                                    + b.top
                                    + ","
                                    + b.right
                                    + ","
                                    + b.bottom
                                    + "]");
                }
            }
        }
    }

    private static boolean displaysWholeDegrees(final float angle) {
        return Math.round(angle * HUD_PRECISION) % HUD_PRECISION == 0;
    }

    private static float jitter(final SplittableRandom random, final float angle) {
        float result;
        do {
            result = angle + random.nextFloat(-AIM_JITTER_DEGREES, AIM_JITTER_DEGREES);
        } while (displaysWholeDegrees(result));
        return result;
    }

    private void saveShot(
            final ClientGameTestContext context,
            final Path outputDir,
            final String name,
            final int minFps,
            final double minTps) {
        context.runOnClient(
                client -> {
                    final var random = new SplittableRandom(name.hashCode());
                    client.player.setYRot(jitter(random, client.player.getYRot()));
                    client.player.setXRot(jitter(random, client.player.getXRot()));
                });
        context.waitTick();
        final double[] perf = readPerformanceMetrics(context);
        LOGGER.info(
                "CAPTURING[{}]: fps={} tps={} pingMs={}",
                name,
                (int) perf[0],
                String.format(Locale.ROOT, "%.1f", perf[1]),
                (long) perf[2]);
        this.checkPerformance(name, "capture", perf, minFps, minTps);
        context.runOnClient(
                client -> {
                    final float yaw = client.player.getYRot();
                    final float pitch = client.player.getXRot();
                    if (displaysWholeDegrees(yaw) || displaysWholeDegrees(pitch)) {
                        throw new IllegalStateException(
                                name + ": round rotation " + yaw + "/" + pitch);
                    }
                    LOGGER.info("{} yaw={} pitch={}", name, yaw, pitch);
                    client.gui.hud.getChat().clearMessages(true);
                    client.gui.toastManager().clear();
                });
        final TestScreenshotOptions options =
                TestScreenshotOptions.of(name)
                        .disableCounterPrefix()
                        .withSize(SCREENSHOT_WIDTH, SCREENSHOT_HEIGHT)
                        .withDestinationDir(
                                this.rejected.containsKey(name)
                                        ? outputDir.resolve("rejected")
                                        : outputDir);
        context.takeScreenshot(options);
    }

    private static void prepareDayClear(final MinecraftServer minecraftServer) {
        final var src = minecraftServer.createCommandSourceStack().withSuppressedOutput();
        minecraftServer
                .getCommands()
                // film-setting: the gallery daytime
                .performPrefixedCommand(src, "time set " + GALLERY_DAYTIME_TICKS);
        // film-setting: the gallery's clear weather
        minecraftServer.getCommands().performPrefixedCommand(src, "weather clear");
    }

    private static void placePlayer(final ServerPlayer player, final Spot spot) {
        player.teleportTo(
                spot.stand().getX() + 0.5D, spot.stand().getY(), spot.stand().getZ() + 0.5D);
        player.setYRot(spot.yaw());
        player.setXRot(spot.pitch());
    }

    private static Waypoint surfaceWaypoint(
            final ServerLevel level,
            final String name,
            final int x,
            final int z,
            final int colour) {
        level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new Waypoint(
                name, new BlockPos(x, y, z), level.dimension().identifier().toString(), colour);
    }

    private static boolean hasSheepLane(
            final ServerLevel level, final BlockPos stand, final float yaw) {
        final double rad = Math.toRadians(yaw);
        final BlockPos sheep =
                BlockPos.containing(
                        stand.getX() + 0.5D - Math.sin(rad) * SHEEP_DISTANCE,
                        stand.getY(),
                        stand.getZ() + 0.5D + Math.cos(rad) * SHEEP_DISTANCE);
        if (!level.getBlockState(sheep.below()).isSolidRender()) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(stand, sheep.above())) {
            if (!level.getBlockState(pos).isAir()) {
                return false;
            }
        }
        return true;
    }

    private static Spot findScenicDrySpot(
            final ServerLevel level,
            final ResourceKey<Biome> biomeKey,
            final BlockPos origin,
            final int searchRadius,
            final boolean requireSheepLane) {
        final var found =
                level.findClosestBiome3d(b -> b.is(biomeKey), origin, searchRadius, 32, 64);
        if (found == null) {
            return null;
        }
        final BlockPos center = found.getFirst();
        Spot best = null;
        int bestScore = -1;
        for (int radius = 0; radius <= 12; radius += 2) {
            for (int dx = -radius; dx <= radius; dx += 2) {
                for (int dz = -radius; dz <= radius; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    final int x = center.getX() + dx * 4;
                    final int z = center.getZ() + dz * 4;
                    level.getChunk(
                            SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                    final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    final BlockPos surface = new BlockPos(x, y - 1, z);
                    final BlockPos stand = surface.above();
                    if (!level.getFluidState(surface).isEmpty()
                            || !level.getBlockState(surface).isSolidRender()
                            || !level.getBiome(stand).is(biomeKey)
                            || !level.canSeeSky(stand)
                            || !level.getBlockState(stand).isAir()
                            || !level.getBlockState(stand.above()).isAir()) {
                        continue;
                    }
                    for (int yawDeg = 0; yawDeg < 360; yawDeg += 45) {
                        if (requireSheepLane
                                && !hasSheepLane(level, stand, yawDeg + SCENIC_YAW_OFFSET)) {
                            continue;
                        }
                        final int score = clearSightline(level, stand, yawDeg, 18);
                        if (score > bestScore) {
                            bestScore = score;
                            best = new Spot(stand, yawDeg + SCENIC_YAW_OFFSET, SCENIC_PITCH, stand);
                        }
                    }
                    if (bestScore >= 18) {
                        return best;
                    }
                }
            }
        }
        return best;
    }

    private static Spot findRunwaySpot(
            final ServerLevel level,
            final ResourceKey<Biome> biomeKey,
            final BlockPos origin,
            final int searchRadius) {
        final var found =
                level.findClosestBiome3d(b -> b.is(biomeKey), origin, searchRadius, 32, 64);
        if (found == null) {
            return null;
        }
        final BlockPos center = found.getFirst();
        for (int radius = 0; radius <= searchRadius; radius += RUNWAY_GRID_BLOCKS) {
            for (int dx = -radius; dx <= radius; dx += RUNWAY_GRID_BLOCKS) {
                final int step = Math.abs(dx) == radius ? RUNWAY_GRID_BLOCKS : 2 * radius;
                for (int dz = -radius; dz <= radius; dz += step) {
                    final int x = center.getX() + dx;
                    final int z = center.getZ() + dz;
                    level.getChunk(
                            SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                    final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    final BlockPos surface = new BlockPos(x, y - 1, z);
                    final BlockPos stand = surface.above();
                    if (!level.getFluidState(surface).isEmpty()
                            || !level.getBlockState(surface).isSolidRender()
                            || !level.getBiome(stand).is(biomeKey)
                            || !level.canSeeSky(stand)) {
                        continue;
                    }
                    for (int yawDeg = 0; yawDeg < 360; yawDeg += 45) {
                        if (isFlatRunway(level, stand, yawDeg, 14)
                                && clearSightline(level, stand, yawDeg, 22) >= 20) {
                            return new Spot(stand, yawDeg + RUNWAY_YAW_OFFSET, RUNWAY_PITCH, stand);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isFlatRunway(
            final ServerLevel level, final BlockPos stand, final int yawDeg, final int length) {
        final double rad = Math.toRadians(yawDeg);
        final double fx = -Math.sin(rad);
        final double fz = Math.cos(rad);
        for (int step = 0; step <= length; step++) {
            final int x = (int) Math.floor(stand.getX() + 0.5D + fx * step);
            final int z = (int) Math.floor(stand.getZ() + 0.5D + fz * step);
            level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
            final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - stand.getY()) > 1) {
                return false;
            }
            final BlockPos surf = new BlockPos(x, y - 1, z);
            if (!level.getFluidState(surf).isEmpty()
                    || !level.getBlockState(surf).isSolidRender()
                    || !level.getBlockState(surf.above()).isAir()
                    || !level.getBlockState(surf.above(2)).isAir()) {
                return false;
            }
        }
        return true;
    }

    private static int clearSightline(
            final ServerLevel level, final BlockPos stand, final int yawDeg, final int maxDist) {
        final double rad = Math.toRadians(yawDeg);
        final double fx = -Math.sin(rad);
        final double fz = Math.cos(rad);
        for (int d = 1; d <= maxDist; d++) {
            final int x = (int) Math.floor(stand.getX() + 0.5D + fx * d);
            final int z = (int) Math.floor(stand.getZ() + 0.5D + fz * d);
            final BlockPos eye = new BlockPos(x, stand.getY() + 1, z);
            if (!level.getBlockState(eye).isAir() || !level.getBlockState(eye.above()).isAir()) {
                return d - 1;
            }
        }
        return maxDist;
    }

    private static Spot findFishingShoreline(
            final ServerLevel level,
            final ResourceKey<Biome> biomeKey,
            final BlockPos origin,
            final int searchRadius) {
        final var found =
                level.findClosestBiome3d(b -> b.is(biomeKey), origin, searchRadius, 32, 64);
        if (found == null) {
            return null;
        }
        final BlockPos center = found.getFirst();
        final int sea = level.getSeaLevel();
        for (int radius = 0; radius <= SHORE_SEARCH_BLOCKS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                final int step = Math.abs(dx) == radius ? 1 : 2 * radius;
                for (int dz = -radius; dz <= radius; dz += step) {
                    final int x = center.getX() + dx;
                    final int z = center.getZ() + dz;
                    level.getChunk(
                            SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                    final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (y < sea || y > sea + 3) {
                        continue;
                    }
                    final BlockPos surface = new BlockPos(x, y - 1, z);
                    final BlockPos stand = surface.above();
                    if (!level.getBiome(stand).is(biomeKey)
                            || !level.getFluidState(surface).isEmpty()
                            || !level.getBlockState(surface).isSolidRender()
                            || !level.canSeeSky(stand)
                            || !level.getBlockState(stand).isAir()
                            || !level.getBlockState(stand.above()).isAir()) {
                        continue;
                    }
                    for (int yawDeg = 0; yawDeg < 360; yawDeg += 45) {
                        final double rad = Math.toRadians(yawDeg);
                        final double fx = -Math.sin(rad);
                        final double fz = Math.cos(rad);
                        final int wx = (int) Math.floor(stand.getX() + 0.5D + fx * 8.0D);
                        final int wz = (int) Math.floor(stand.getZ() + 0.5D + fz * 8.0D);
                        level.getChunk(
                                SectionPos.blockToSectionCoord(wx),
                                SectionPos.blockToSectionCoord(wz));
                        final BlockPos waterTop = new BlockPos(wx, sea - 1, wz);
                        if (level.getFluidState(waterTop).is(FluidTags.WATER)
                                && FishingHud.isOpenWater(level, waterTop)
                                && clearSightline(level, stand, yawDeg, 12) >= 12) {
                            return new Spot(
                                    stand, yawDeg + SHORE_YAW_OFFSET, SHORE_PITCH, waterTop);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static void enchant(
            final HolderLookup.RegistryLookup<Enchantment> ench,
            final ItemStack stack,
            final ResourceKey<Enchantment> key,
            final int level) {
        stack.enchant(ench.getOrThrow(key), level);
    }

    private static ItemStack enchantedRod(
            final HolderLookup.RegistryLookup<Enchantment> ench,
            final int damage,
            final boolean includeMending) {
        final ItemStack rod = new ItemStack(Items.FISHING_ROD);
        enchant(ench, rod, Enchantments.LUCK_OF_THE_SEA, 3);
        enchant(ench, rod, Enchantments.LURE, 3);
        enchant(ench, rod, Enchantments.UNBREAKING, 3);
        if (includeMending) {
            enchant(ench, rod, Enchantments.MENDING, 1);
        }
        rod.setDamageValue(damage);
        return rod;
    }

    private static ItemStack enchantedBow(
            final HolderLookup.RegistryLookup<Enchantment> ench, final int damage) {
        final ItemStack bow = new ItemStack(Items.BOW);
        enchant(ench, bow, Enchantments.POWER, 4);
        enchant(ench, bow, Enchantments.UNBREAKING, 3);
        bow.setDamageValue(damage);
        return bow;
    }

    private static ItemStack damaged(final Item item, final int damage) {
        final ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    private static void equipStandardHotbar(
            final ServerPlayer player,
            final ItemStack sword,
            final ItemStack rod,
            final ItemStack bow,
            final int selectedSlot,
            final int pearls,
            final Item foodItem,
            final int foodCount,
            final int goldenApples,
            final Item blockItem,
            final int blockCount,
            final int arrowsSlot9,
            final int arrowsSlot10) {
        player.getInventory().clearContent();
        player.getInventory().setItem(0, sword);
        player.getInventory().setItem(1, rod);
        player.getInventory().setItem(2, bow);
        player.getInventory().setItem(3, new ItemStack(Items.ENDER_PEARL, pearls));
        player.getInventory().setItem(4, new ItemStack(foodItem, foodCount));
        player.getInventory().setItem(5, new ItemStack(Items.GOLDEN_APPLE, goldenApples));
        player.getInventory().setItem(6, new ItemStack(Items.LAVA_BUCKET));
        player.getInventory().setItem(7, new ItemStack(blockItem, blockCount));
        player.getInventory().setItem(8, new ItemStack(Items.WATER_BUCKET));
        if (arrowsSlot9 > 0) {
            player.getInventory().setItem(9, new ItemStack(Items.ARROW, arrowsSlot9));
        }
        if (arrowsSlot10 > 0) {
            player.getInventory().setItem(10, new ItemStack(Items.ARROW, arrowsSlot10));
        }
        player.getInventory().setSelectedSlot(selectedSlot);
        player.connection.send(new ClientboundSetHeldSlotPacket(selectedSlot));
        player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    private static void equipArmor(
            final ServerPlayer player,
            final ItemStack head,
            final ItemStack chest,
            final ItemStack legs,
            final ItemStack feet) {
        player.setItemSlot(EquipmentSlot.HEAD, head);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.FEET, feet);
    }
}
