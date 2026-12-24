package io.github.brainage04.brainagehud.recording;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.event.ModPacketEvents;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.ReachHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryPreset;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import io.github.brainage04.minecraftmodconventions.ShowcaseStandard;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Takes the five store pictures of BrainageHUD, with the numbers the game measured. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class BrainageHudNaturalGallery implements FabricClientGameTest {
    // The places are picked for the clearing-frozen-peak-ring world in gallery-worlds.json, and
    // the angles are uneven so the position HUD shows no round numbers.
    private static final GalleryView CHERRY_GROVE =
            new GalleryView(40.5D, 118.0D, -7.5D, 6.66866F, 1.4540625F);
    private static final GalleryView SAVANNA =
            new GalleryView(-11.5D, 120.0D, -291.5D, 131.58163F, 4.374067F);
    private static final GalleryView RIVER =
            new GalleryView(-1291.5D, 63.0D, -1264.5D, 49.419395F, 15.661558F);
    private static final GalleryView BEACH =
            new GalleryView(1748.5D, 63.0D, -643.5D, 184.75105F, 15.131161F);
    private static final GalleryView PLAINS =
            new GalleryView(-1903.5D, 94.0D, 1704.5D, 96.35834F, 17.458467F);
    private static final int GALLERY_GUI_SCALE = 2;

    /** Until the client hears a sound of the server. */
    private static final int SOUND_TICKS = 3;

    /** Until the editor has placed every element. */
    private static final int EDITOR_TICKS = 5;

    private static final int MIN_FPS = 20;
    private static final double MIN_TPS = 19.9D;
    private static final int TPS_TIMEOUT_TICKS = 120 * SharedConstants.TICKS_PER_SECOND;
    private static final int TERRAIN_TICKS = 28 * SharedConstants.TICKS_PER_SECOND;
    private static final int FISHING_TIMEOUT_TICKS = 150;
    private static final int CAST_TICKS = 20;
    private static final int SPRINT_TICKS = 14;
    private static final int ITEM_LOG_TICKS = 12;
    private static final int LOGGED_ITEMS = 4;
    private static final int MOST_ATTEMPTS = 10;
    private static final Pattern PADDING = Pattern.compile("[\\p{Z}]+");
    private static final double MIN_SPRINT_STEP = 3.5D / SharedConstants.TICKS_PER_SECOND;

    private NaturalGallery gallery;
    private ClientGameTestContext context;

    @Override
    public void runTest(final ClientGameTestContext testContext) {
        NaturalGallery.run(
                testContext,
                Difficulty.EASY,
                level -> {
                    final MinecraftServer server = level.getServer();
                    server.getGameRules().set(GameRules.ADVANCE_TIME, true, server);
                    server.getGameRules().set(GameRules.NATURAL_HEALTH_REGENERATION, true, server);
                    return CHERRY_GROVE;
                },
                this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        this.context = session.context();
        this.context
                .getInput()
                .resizeWindow(ShowcaseStandard.SHOWCASE_WIDTH, ShowcaseStandard.SHOWCASE_HEIGHT);
        this.context.runOnClient(
                client -> {
                    client.options.framerateLimit().set(Options.UNLIMITED_FRAMERATE_CUTOFF);
                    // the mod did this at its first start, and the test client set the options back
                    client.options.showSubtitles().set(true);
                    client.options.guiScale().set(GALLERY_GUI_SCALE);
                    client.resizeGui();
                });
        applyBaseHudConfig(this.context);
        if (this.gallery.wants("01-hud-overview")) {
            this.overview();
        }
        if (this.gallery.wants("02-waypoints-in-the-world")) {
            this.waypoints();
        }
        if (this.gallery.wants("03-fishing-hud-unenchanted")) {
            this.fish(
                    "03-fishing-hud-unenchanted",
                    RIVER,
                    level ->
                            kit(
                                            Items.IRON_HELMET, 28,
                                            Items.IRON_CHESTPLATE, 54,
                                            Items.IRON_LEGGINGS, 37,
                                            Items.IRON_BOOTS, 44)
                                    .hotbar(
                                            worn(sword(level, Items.IRON_SWORD, 2, 0, 0), 63),
                                            worn(new ItemStack(Items.FISHING_ROD), 12),
                                            worn(new ItemStack(Items.BOW), 58),
                                            new ItemStack(Items.ENDER_PEARL, 6),
                                            new ItemStack(Items.COOKED_BEEF, 14),
                                            new ItemStack(Items.GOLDEN_APPLE, 2),
                                            new ItemStack(Items.LAVA_BUCKET),
                                            new ItemStack(Items.COBBLESTONE, 29),
                                            new ItemStack(Items.WATER_BUCKET))
                                    .backpack(new ItemStack(Items.ARROW, 28))
                                    .vitals(20.0F, 15, 9, 0.82F, 0.0F),
                    "Chances: Fish 85%, Treasure 5%, Junk 10%",
                    effect(MobEffects.NIGHT_VISION, 252, 0));
        }
        if (this.gallery.wants("04-fishing-hud-max-enchanted")) {
            this.fish(
                    "04-fishing-hud-max-enchanted",
                    BEACH,
                    level ->
                            kit(
                                            Items.DIAMOND_HELMET, 19,
                                            Items.DIAMOND_CHESTPLATE, 44,
                                            Items.DIAMOND_LEGGINGS, 31,
                                            Items.DIAMOND_BOOTS, 25)
                                    .hotbar(
                                            worn(sword(level, Items.DIAMOND_SWORD, 5, 3, 1), 96),
                                            rod(level, 3, true),
                                            bow(level, 19),
                                            new ItemStack(Items.ENDER_PEARL, 15),
                                            new ItemStack(Items.BREAD, 31),
                                            new ItemStack(Items.GOLDEN_APPLE, 6),
                                            new ItemStack(Items.LAVA_BUCKET),
                                            new ItemStack(Items.COBBLED_DEEPSLATE, 61),
                                            new ItemStack(Items.WATER_BUCKET))
                                    .backpack(
                                            new ItemStack(Items.ARROW, 64),
                                            new ItemStack(Items.ARROW, 18))
                                    .vitals(20.0F, 20, 42, 0.18F, 0.0F),
                    "Chances: Fish 85%, Treasure 11%, Junk 4%",
                    effect(MobEffects.WATER_BREATHING, 318, 0),
                    effect(MobEffects.FIRE_RESISTANCE, 145, 0));
        }
        if (this.gallery.wants("05-pink-sheep-plains")) {
            this.pinkSheep();
        }
        if (this.gallery.asksFor("hud-editor")) {
            this.editor();
        }
    }

    /** HudRendererLib's store picture: its editor with every element of this mod. */
    private void editor() {
        this.stage(
                BEACH,
                level ->
                        kit(
                                        Items.DIAMOND_HELMET, 19,
                                        Items.DIAMOND_CHESTPLATE, 44,
                                        Items.DIAMOND_LEGGINGS, 31,
                                        Items.DIAMOND_BOOTS, 25)
                                .hotbar(
                                        rod(level, 3, false),
                                        new ItemStack(Items.ARROW, 57),
                                        new ItemStack(Items.ENDER_PEARL, 13),
                                        new ItemStack(Items.BREAD, 12),
                                        new ItemStack(Items.COOKED_BEEF, 5))
                                .vitals(20.0F, 20, 42, 0.18F, 0.0F),
                effect(MobEffects.SPEED, 318, 1),
                effect(MobEffects.REGENERATION, 145, 0));
        this.gallery.turnClient(BEACH);
        this.gallery.clearHud();
        this.context.runOnClient(
                client -> {
                    client.options.guiScale().set(GalleryPreset.GUI_SCALE);
                    client.resizeGui();
                });
        this.context.setScreen(HudElementEditor::new);
        this.context.waitTicks(EDITOR_TICKS);
        final CoreSettings keystrokes = ConfigUtils.getConfig().keystrokesHudConfig.coreSettings;
        final var box = HudElementEditor.CORE_SETTINGS_ELEMENTS.get(keystrokes.elementId).corners;
        this.context
                .getInput()
                .setCursorPos(
                        (box.left + box.right) * GalleryPreset.GUI_SCALE / 2.0D,
                        (box.top + box.bottom) * GalleryPreset.GUI_SCALE / 2.0D);
        this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        this.context.waitTicks(EDITOR_TICKS);
        this.context.waitFor(_ -> runsSmoothly(), TPS_TIMEOUT_TICKS);
        this.gallery.capture("hud-editor");
        this.context.setScreen(() -> null);
    }

    private void overview() {
        this.stage(
                CHERRY_GROVE,
                level ->
                        kit(
                                        Items.DIAMOND_HELMET, 65,
                                        Items.DIAMOND_CHESTPLATE, 57,
                                        Items.IRON_LEGGINGS, 41,
                                        Items.DIAMOND_BOOTS, 40)
                                .hotbar(
                                        worn(sword(level, Items.DIAMOND_SWORD, 4, 3, 1), 214),
                                        rod(level, 15, true),
                                        bow(level, 34),
                                        new ItemStack(Items.ENDER_PEARL, 12),
                                        new ItemStack(Items.COOKED_BEEF, 27),
                                        new ItemStack(Items.GOLDEN_APPLE, 3),
                                        new ItemStack(Items.LAVA_BUCKET),
                                        new ItemStack(Items.COBBLESTONE, 43),
                                        new ItemStack(Items.WATER_BUCKET))
                                .backpack(new ItemStack(Items.ARROW, 45))
                                .vitals(20.0F, 17, 27, 0.65F, 0.0F),
                effect(MobEffects.SPEED, 102, 1),
                effect(MobEffects.REGENERATION, 38, 0));
        this.setItemLog(true);
        this.gallery.turnClient(CHERRY_GROVE);
        this.untilTicksKeepUp(
                () -> {
                    this.gallery.onServer(
                            viewer -> {
                                for (int slot = 12; slot <= 14; slot++) {
                                    viewer.getInventory().setItem(slot, ItemStack.EMPTY);
                                }
                                viewer.getInventory()
                                        .setItem(4, new ItemStack(Items.COOKED_BEEF, 27));
                            });
                    this.context.waitTicks(ITEM_LOG_TICKS);
                    this.context.runOnClient(_ -> ModItemLogEvents.log().reset());
                    this.context.waitTicks(ITEM_LOG_TICKS);
                    this.gallery.onServer(
                            viewer -> {
                                viewer.setHealth(18.0F);
                                viewer.getInventory().setItem(12, new ItemStack(Items.DIAMOND, 4));
                                viewer.getInventory()
                                        .setItem(13, new ItemStack(Items.IRON_ORE, 12));
                                viewer.getInventory()
                                        .setItem(14, new ItemStack(Items.CHERRY_LOG, 16));
                                viewer.getInventory().getItem(4).shrink(1);
                            });
                    this.context.waitTicks(ITEM_LOG_TICKS);
                });
        this.context.runOnClient(
                _ ->
                        ClientGameTestScenes.require(
                                ModItemLogEvents.log().size() == LOGGED_ITEMS,
                                "The item log must show its four rows"));
        this.hear("entity.sheep.ambient", CHERRY_GROVE.at(-2.0D, -5.0D, 0.0D));
        this.hear("entity.item.pickup", CHERRY_GROVE.at(1.0D, 0.0D, 0.0D));
        this.save("01-hud-overview");
        this.setItemLog(false);
    }

    /** A shared server can fall behind for a moment, and the scene does not last. */
    private void untilTicksKeepUp(final Runnable scene) {
        for (int attempt = 0; attempt < MOST_ATTEMPTS; attempt++) {
            this.context.waitFor(_ -> runsSmoothly(), TPS_TIMEOUT_TICKS);
            scene.run();
            if (this.context.computeOnClient(_ -> runsSmoothly())) {
                return;
            }
        }
        throw new AssertionError("The server lagged in all " + MOST_ATTEMPTS + " attempts");
    }

    private void setItemLog(final boolean shown) {
        this.context.runOnClient(
                _ -> {
                    ModItemLogEvents.log().reset();
                    ConfigUtils.getConfig().itemLogHudConfig.coreSettings.enabled = shown;
                });
    }

    private void waypoints() {
        this.stage(
                SAVANNA,
                level ->
                        kit(
                                        Items.IRON_HELMET, 39,
                                        Items.DIAMOND_CHESTPLATE, 142,
                                        Items.IRON_LEGGINGS, 64,
                                        Items.IRON_BOOTS, 48)
                                .hotbar(
                                        worn(sword(level, Items.IRON_SWORD, 3, 2, 0), 84),
                                        rod(level, 22, false),
                                        bow(level, 71),
                                        new ItemStack(Items.ENDER_PEARL, 7),
                                        new ItemStack(Items.BREAD, 19),
                                        new ItemStack(Items.GOLDEN_APPLE, 5),
                                        new ItemStack(Items.LAVA_BUCKET),
                                        new ItemStack(Items.OAK_PLANKS, 56),
                                        new ItemStack(Items.WATER_BUCKET))
                                .backpack(new ItemStack(Items.ARROW, 54))
                                .vitals(16.0F, 19, 14, 0.30F, 4.0F),
                effect(MobEffects.SPEED, 135, 0));
        final List<Waypoint> places =
                this.gallery
                        .server()
                        .computeOnServer(
                                server ->
                                        List.of(
                                                waypoint(
                                                        server.overworld(),
                                                        "Savanna Outpost",
                                                        SAVANNA.at(34.0D, 2.0D, 0.0D),
                                                        0xFF5555),
                                                waypoint(
                                                        server.overworld(),
                                                        "Acacia Camp",
                                                        SAVANNA.at(74.0D, 22.0D, 0.0D),
                                                        0xFFFFFF),
                                                waypoint(
                                                        server.overworld(),
                                                        "Ridge Base",
                                                        SAVANNA.at(210.0D, -58.0D, 0.0D),
                                                        0x55FFFF)));
        this.showWaypoints(places);
        this.context.waitTicks(TERRAIN_TICKS);
        this.gallery.onServer(viewer -> viewer.addEffect(effect(MobEffects.ABSORPTION, 48, 0)));
        try {
            this.untilTicksKeepUp(
                    () -> {
                        this.context.getInput().releaseKey(options -> options.keySprint);
                        this.context.getInput().releaseKey(options -> options.keyUp);
                        this.gallery.onServer(SAVANNA::place);
                        this.gallery.look(SAVANNA, CameraType.FIRST_PERSON);
                        this.context.waitTicks(ITEM_LOG_TICKS);
                        this.context.getInput().holdKey(options -> options.keyUp);
                        this.context.getInput().holdKey(options -> options.keySprint);
                        this.context.waitTicks(SPRINT_TICKS);
                    });
            this.context.runOnClient(
                    client ->
                            ClientGameTestScenes.require(
                                    Math.hypot(
                                                    client.player.getX() - client.player.xo,
                                                    client.player.getZ() - client.player.zo)
                                            >= MIN_SPRINT_STEP,
                                    "The player must be sprinting in the waypoint picture"));
            this.save("02-waypoints-in-the-world");
        } finally {
            this.context.getInput().releaseKey(options -> options.keySprint);
            this.context.getInput().releaseKey(options -> options.keyUp);
            this.showWaypoints(List.of());
        }
    }

    private void showWaypoints(final List<Waypoint> places) {
        this.context.runOnClient(
                _ -> {
                    final List<Waypoint> stored = WaypointStore.current().orElseThrow();
                    stored.clear();
                    stored.addAll(places);
                    ConfigUtils.getConfig().waypointConfig.showInWorld = !places.isEmpty();
                    ConfigUtils.getConfig().waypointConfig.alwaysShowNames = !places.isEmpty();
                });
    }

    private static Waypoint waypoint(
            final ServerLevel level, final String name, final Vec3 at, final int colour) {
        final int x = Mth.floor(at.x);
        final int z = Mth.floor(at.z);
        final int y =
                ClientGameTestScenes.topY(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new Waypoint(
                name, new BlockPos(x, y, z), level.dimension().identifier().toString(), colour);
    }

    private static String unpadded(final String text) {
        return PADDING.matcher(text).replaceAll("");
    }

    private void fish(
            final String shot,
            final GalleryView shore,
            final Function<ServerLevel, GalleryKit> kit,
            final String chances,
            final MobEffectInstance... effects) {
        this.stage(shore, level -> kit.apply(level).selected(1), effects);
        this.context.getInput().pressKey(options -> options.keyUse);
        this.context.waitFor(
                _ -> {
                    final String lines =
                            unpadded(
                                    new FishingHud()
                                            .getLines().stream()
                                                    .map(Component::getString)
                                                    .collect(Collectors.joining("\n")));
                    return lines.contains(unpadded("Open water: yes"))
                            && lines.contains(unpadded("Treasure: possible"))
                            && lines.contains(unpadded(chances));
                },
                FISHING_TIMEOUT_TICKS);
        this.context.waitTicks(CAST_TICKS);
        this.capture(shot, shore);
        this.context.getInput().pressKey(options -> options.keyUse);
        this.context.waitTicks(5);
    }

    private void pinkSheep() {
        this.stage(
                PLAINS,
                level ->
                        kit(
                                        Items.IRON_HELMET, 52,
                                        Items.DIAMOND_CHESTPLATE, 88,
                                        Items.DIAMOND_LEGGINGS, 73,
                                        Items.IRON_BOOTS, 31)
                                .hotbar(
                                        lootingSword(level),
                                        rod(level, 18, true),
                                        bow(level, 42),
                                        new ItemStack(Items.ENDER_PEARL, 11),
                                        new ItemStack(Items.COOKED_BEEF, 22),
                                        new ItemStack(Items.GOLDEN_APPLE, 4),
                                        new ItemStack(Items.LAVA_BUCKET),
                                        new ItemStack(Items.OAK_PLANKS, 38),
                                        new ItemStack(Items.WATER_BUCKET))
                                .backpack(new ItemStack(Items.ARROW, 49))
                                .vitals(20.0F, 18, 19, 0.52F, 0.0F),
                effect(MobEffects.SPEED, 54, 1),
                effect(MobEffects.JUMP_BOOST, 96, 0));
        this.gallery.onServer(
                viewer -> {
                    final Sheep sheep =
                            EntityTypes.SHEEP.create(viewer.level(), EntitySpawnReason.COMMAND);
                    final Vec3 at = PLAINS.at(2.8D, 0.0D, 0.0D);
                    sheep.setColor(DyeColor.PINK);
                    sheep.setPos(
                            at.x,
                            ClientGameTestScenes.topY(
                                    viewer.level(),
                                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                    Mth.floor(at.x),
                                    Mth.floor(at.z)),
                            at.z);
                    sheep.setYRot(PLAINS.yaw() + 143.6F);
                    sheep.setYHeadRot(PLAINS.yaw() + 152.9F);
                    sheep.setNoAi(true);
                    viewer.level().addFreshEntity(sheep);
                    viewer.setHealth(17.0F);
                });
        this.context.waitFor(_ -> new ReachHud().getLines().toString().contains("Sheep"));
        this.gallery.turnClient(PLAINS);
        this.context.waitFor(_ -> runsSmoothly(), TPS_TIMEOUT_TICKS);
        this.hear("entity.sheep.ambient", PLAINS.at(2.8D, 0.0D, 0.0D));
        this.save("05-pink-sheep-plains");
    }

    private void stage(
            final GalleryView view,
            final Function<ServerLevel, GalleryKit> kit,
            final MobEffectInstance... effects) {
        this.gallery.onServer(
                viewer -> {
                    ClientGameTestScenes.runCommand(
                            viewer.level().getServer(), GalleryPreset.TimeOfDay.DAYTIME.command());
                    viewer.setGameMode(GameType.SURVIVAL);
                    kit.apply(viewer.level()).equip(viewer);
                    view.place(viewer);
                    for (MobEffectInstance effect : effects) {
                        viewer.addEffect(effect);
                    }
                });
        this.gallery.look(view, CameraType.FIRST_PERSON);
        this.gallery.settle();
        this.context.waitTicks(TERRAIN_TICKS);
    }

    private void capture(final String name, final GalleryView view) {
        this.gallery.turnClient(view);
        this.context.waitFor(_ -> runsSmoothly(), TPS_TIMEOUT_TICKS);
        this.save(name);
    }

    /** Plays a sound at a place, so that the picture has its subtitle. */
    private void hear(final String sound, final Vec3 place) {
        this.gallery.onServer(
                viewer ->
                        viewer.level()
                                .playSound(
                                        null,
                                        place.x,
                                        place.y,
                                        place.z,
                                        BuiltInRegistries.SOUND_EVENT.getValue(
                                                Identifier.withDefaultNamespace(sound)),
                                        SoundSource.NEUTRAL,
                                        1.0F,
                                        1.0F));
        this.context.waitTicks(SOUND_TICKS);
    }

    private void save(final String name) {
        this.gallery.clearHud();
        this.context.runOnClient(
                _ -> {
                    ClientGameTestScenes.require(
                            runsSmoothly(), name + ": the server or the client lags");
                    assertNoHudOverlaps(name);
                });
        this.gallery.capture(name);
    }

    /** The Performance HUD shows the frame rate, which is 0 after a long pause. */
    private static boolean runsSmoothly() {
        return ModPacketEvents.hasTps()
                && ModPacketEvents.getTps() >= MIN_TPS
                && Minecraft.getInstance().getFps() >= MIN_FPS;
    }

    private static void applyBaseHudConfig(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    final ModConfig config = ConfigUtils.getConfig();
                    config.positionHudConfig.coreSettings.enabled = true;
                    config.performanceHudConfig.coreSettings.enabled = true;
                    config.statusEffectHudConfig.coreSettings.enabled = true;
                    config.statusEffectHudConfig.hideVanillaStatusEffects = true;
                    config.toggleSprintHudConfig.coreSettings.enabled = true;
                    config.dateTimeHudConfig.coreSettings.enabled = true;
                    config.keystrokesHudConfig.coreSettings.enabled = true;
                    config.entityHudConfig.coreSettings.enabled = true;
                    config.motionHudConfig.coreSettings.enabled = true;
                    config.foodHudConfig.coreSettings.enabled = true;
                    config.projectileHudConfig.coreSettings.enabled = true;
                    config.armourInfoHudConfig.coreSettings.enabled = true;
                    config.enchantInfoHudConfig.coreSettings.enabled = true;
                    config.reachHudConfig.coreSettings.enabled = true;
                    config.fishingHudConfig.coreSettings.enabled = true;
                    config.itemLogHudConfig.coreSettings.enabled = true;
                    config.waypointConfig.showInWorld = false;
                    config.waypointConfig.showWorldCentre = false;
                });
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

    private static MobEffectInstance effect(
            final Holder<MobEffect> effect, final int seconds, final int amplifier) {
        return new MobEffectInstance(
                effect, SharedConstants.TICKS_PER_SECOND * seconds, amplifier, false, false, true);
    }

    private static GalleryKit kit(
            final Item helmet,
            final int helmetDamage,
            final Item chestplate,
            final int chestplateDamage,
            final Item leggings,
            final int leggingsDamage,
            final Item boots,
            final int bootsDamage) {
        return GalleryKit.wearing(
                worn(new ItemStack(helmet), helmetDamage),
                worn(new ItemStack(chestplate), chestplateDamage),
                worn(new ItemStack(leggings), leggingsDamage),
                worn(new ItemStack(boots), bootsDamage));
    }

    private static ItemStack sword(
            final ServerLevel level,
            final Item item,
            final int sharpness,
            final int unbreaking,
            final int mending) {
        final ItemStack sword =
                ClientGameTestScenes.enchanted(level, item, Enchantments.SHARPNESS, sharpness);
        if (unbreaking > 0) {
            ClientGameTestScenes.enchant(level, sword, Enchantments.UNBREAKING, unbreaking);
        }
        if (mending > 0) {
            ClientGameTestScenes.enchant(level, sword, Enchantments.MENDING, mending);
        }
        return sword;
    }

    private static ItemStack lootingSword(final ServerLevel level) {
        final ItemStack sword = sword(level, Items.DIAMOND_SWORD, 5, 3, 1);
        ClientGameTestScenes.enchant(level, sword, Enchantments.LOOTING, 3);
        return worn(sword, 219);
    }

    private static ItemStack rod(final ServerLevel level, final int damage, final boolean mending) {
        final ItemStack rod =
                ClientGameTestScenes.enchanted(
                        level, Items.FISHING_ROD, Enchantments.LUCK_OF_THE_SEA, 3);
        ClientGameTestScenes.enchant(level, rod, Enchantments.LURE, 3);
        ClientGameTestScenes.enchant(level, rod, Enchantments.UNBREAKING, 3);
        if (mending) {
            ClientGameTestScenes.enchant(level, rod, Enchantments.MENDING, 1);
        }
        return worn(rod, damage);
    }

    private static ItemStack bow(final ServerLevel level, final int damage) {
        final ItemStack bow =
                ClientGameTestScenes.enchanted(level, Items.BOW, Enchantments.POWER, 4);
        ClientGameTestScenes.enchant(level, bow, Enchantments.UNBREAKING, 3);
        return worn(bow, damage);
    }

    private static ItemStack worn(final ItemStack stack, final int damage) {
        stack.setDamageValue(damage);
        return stack;
    }
}
