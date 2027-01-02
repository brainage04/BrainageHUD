package io.github.brainage04.brainagehud.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.hud.ToggleSprintHud;
import io.github.brainage04.brainagehud.shared.CaptureInputs;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.FluidIds;
import net.minecraft.world.phys.BlockHitResult;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLScancode;

/** Both loaders play the same keyboard sequence in a fresh flat world. */
public final class MovementScenario {
    @FunctionalInterface
    public interface IClientThread {
        void run(Consumer<Minecraft> action);
    }

    @FunctionalInterface
    public interface IServerThread {
        void run(Consumer<MinecraftServer> action);
    }

    private static final String DIRECTORY = System.getenv("BRAINAGEHUD_MOVEMENT_DIR");
    private static final int SETTLE_TICKS = 10;
    private static final long DISPLAY_NANOS = TimeUnit.MILLISECONDS.toNanos(400);
    private static final String START = "tp @a 0.5 4 0.5 0 12";
    private final List<Runnable> restoreOptions = new ArrayList<>();
    private final IClientThread thread;
    private final IServerThread serverThread;
    private final BiConsumer<Integer, Integer> resize;
    private final IntConsumer waitTicks;
    private final List<CompletableFuture<Void>> screenshots = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final List<String> bounds = new ArrayList<>();
    private final Path output;
    private ToggleSprintHud hud;
    private int width;
    private int height;
    private int scale;
    private boolean sprint;
    private boolean sneak;
    private boolean subtitles;
    private boolean centre;
    private boolean internalValues;
    private boolean enabled;
    private boolean waypoints;
    private int startTick;

    public MovementScenario(
            final IClientThread thread,
            final IServerThread serverThread,
            final BiConsumer<Integer, Integer> resize,
            final IntConsumer waitTicks) {
        this.thread = thread;
        this.serverThread = serverThread;
        this.resize = resize;
        this.waitTicks = waitTicks;
        this.output = capturing() ? Path.of(DIRECTORY.strip()) : null;
    }

    /** A movement capture is a standalone run; normal GameTests still run every scenario. */
    static boolean capturing() {
        return DIRECTORY != null && !DIRECTORY.isBlank();
    }

    /** Build every chunk with the classic four layers, not a raised platform at spawn. */
    static WorldDimensions dimensions(final HolderLookup.Provider registries) {
        final WorldDimensions dimensions =
                registries
                        .lookupOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(WorldPresets.FLAT)
                        .value()
                        .createWorldDimensions();
        final var flat = ((FlatLevelSource) dimensions.overworld()).settings();
        final var layers =
                List.of(
                        new FlatLayerInfo(64, Blocks.AIR),
                        new FlatLayerInfo(1, Blocks.BEDROCK),
                        new FlatLayerInfo(2, Blocks.DIRT),
                        new FlatLayerInfo(1, Blocks.GRASS_BLOCK));
        return dimensions.replaceOverworldGenerator(
                registries,
                new FlatLevelSource(
                        flat.withBiomeAndLayers(
                                layers, flat.structureOverrides(), flat.getBiome())));
    }

    public static void prepare(final MinecraftServer server) {
        commands(
                server,
                "gamerule advance_time false",
                "gamerule advance_weather false",
                "gamerule spawn_mobs false",
                "weather clear",
                "time set noon",
                "gamemode survival @a",
                START);
    }

    private static void commands(final MinecraftServer server, final String... commands) {
        final var source = server.createCommandSourceStack().withSuppressedOutput();
        for (String command : commands) {
            server.getCommands().performPrefixedCommand(source, command);
        }
    }

    public void run() {
        try {
            if (this.output != null) {
                Files.createDirectories(this.output);
                this.events.add("tick\tepoch_ms\tevent\tx\ty\tz\tyaw\tpitch");
            }
            this.thread.run(this::configure);
            try {
                this.resize.accept(1920, 1080);
                this.thread.run(
                        client -> {
                            // film-setting: compare the same scale across game versions
                            client.options.guiScale().set(3);
                            client.resizeGui();
                        });
                this.play();
                if (this.output != null) {
                    Files.write(this.output.resolve("events.tsv"), this.events);
                    Files.write(this.output.resolve("element-bounds.tsv"), this.bounds);
                }
            } finally {
                this.resize.accept(this.width, this.height);
                this.thread.run(this::restore);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private <T> void override(final OptionInstance<T> option, final T value) {
        final T previous = option.get();
        if (!previous.equals(value)) {
            this.restoreOptions.add(() -> option.set(previous));
            option.set(value);
        }
    }

    private void configure(final Minecraft client) {
        this.hud =
                HudRenderer.REGISTERED_ELEMENTS.stream()
                        .filter(ToggleSprintHud.class::isInstance)
                        .map(ToggleSprintHud.class::cast)
                        .findFirst()
                        .orElseThrow();
        final ModConfig config = ConfigUtils.getConfig();
        this.enabled = config.toggleSprintHudConfig.coreSettings.enabled;
        this.internalValues = config.toggleSprintHudConfig.showInternalValues;
        config.toggleSprintHudConfig.coreSettings.enabled = true;
        config.toggleSprintHudConfig.showInternalValues = false;
        this.centre = config.waypointConfig.showWorldCentre;
        this.waypoints = config.waypointConfig.showInWorld;
        config.waypointConfig.showWorldCentre = false;
        config.waypointConfig.showInWorld = false;
        final Window window = client.getWindow();
        this.width = window.getWidth();
        this.height = window.getHeight();
        this.scale = client.options.guiScale().get();
        this.sprint = client.options.toggleSprint().get();
        this.sneak = client.options.toggleCrouch().get();
        this.subtitles = client.options.showSubtitles().get();
        client.options.showSubtitles().set(false);
        client.options.toggleSprint().set(false);
        client.options.toggleCrouch().set(false);
        client.gui.hud.getChat().clearMessages(false);
        client.gui.toastManager().clear();
        if (this.output != null) {
            this.override(client.options.attackIndicator(), AttackIndicatorStatus.CROSSHAIR);
            this.override(client.options.mainHand(), HumanoidArm.RIGHT);
            this.override(client.options.renderDistance(), 6);
            this.override(client.options.fov(), 70);
            this.override(client.options.fovEffectScale(), 1.0);
            this.override(client.options.bobView(), false);
            this.override(client.options.cloudStatus(), CloudStatus.OFF);
            this.override(client.options.gamma(), 0.5);
            CaptureInputs.current = new CaptureInputs();
        }
        this.startTick = client.player.tickCount;
        this.event(client, "hold-mode");
    }

    private void restore(final Minecraft client) {
        if (this.output != null) {
            CaptureInputs.current = null;
            this.restoreOptions.forEach(Runnable::run);
        }
        KeyMapping.releaseAll();
        KeyMapping.resetToggleKeys();
        client.options.toggleSprint().set(this.sprint);
        client.options.toggleCrouch().set(this.sneak);
        client.options.showSubtitles().set(this.subtitles);
        // film-setting: restore the size the next GameTest expects
        client.options.guiScale().set(this.scale);
        client.resizeGui();
        final ModConfig config = ConfigUtils.getConfig();
        config.waypointConfig.showWorldCentre = this.centre;
        config.waypointConfig.showInWorld = this.waypoints;
        config.toggleSprintHudConfig.coreSettings.enabled = this.enabled;
        config.toggleSprintHudConfig.showInternalValues = this.internalValues;
    }

    private void play() {
        this.await("classic flat spawn", MovementScenario::atStart);
        this.capture("standing", "[Standing]", TextColor.GRAY);
        this.key(InputConstants.KEY_W, true);
        this.capture("walking", "[Walking (Vanilla)]", TextColor.GRAY);
        this.key(InputConstants.KEY_LCONTROL, true);
        this.capture("sprinting", "[Sprinting (Vanilla)]", TextColor.WHITE);
        this.key(InputConstants.KEY_LCONTROL, false);
        this.key(InputConstants.KEY_W, false);
        this.key(InputConstants.KEY_LSHIFT, true);
        this.capture("sneaking", "[Sneaking (Vanilla)]", TextColor.WHITE);
        this.key(InputConstants.KEY_LSHIFT, false);
        this.thread.run(
                client -> {
                    client.options.toggleSprint().set(true);
                    client.options.toggleCrouch().set(true);
                    this.event(client, "toggle-mode");
                });
        this.tap(InputConstants.KEY_LCONTROL);
        this.waitTicks.accept(3);
        this.thread.run(
                client -> {
                    if (!client.options.keySprint.isDown()) {
                        throw new AssertionError("Sprint did not stay toggled after release");
                    }
                    this.checkLabel("[Standing]", TextColor.GRAY);
                });
        this.key(InputConstants.KEY_W, true);
        this.capture("sprint-toggled", "[Sprinting (Toggled)]", TextColor.WHITE);
        this.key(InputConstants.KEY_W, false);
        this.tap(InputConstants.KEY_LCONTROL);
        this.tap(InputConstants.KEY_LSHIFT);
        this.capture("sneak-toggled", "[Sneaking (Toggled)]", TextColor.WHITE);
        this.thread.run(
                client -> {
                    this.hud.getElementConfig().showInternalValues = true;
                    final var rows =
                            this.hud.getLines().stream()
                                    .map(row -> plain(row.getString()))
                                    .toList();
                    if (!rows.equals(
                            List.of(
                                    "Sprint toggle: true",
                                    "Sprint key: false",
                                    "Sneak toggle: true",
                                    "Sneak key: true",
                                    "[Sneaking (Toggled)]"))) {
                        throw new AssertionError("Incorrect internal values: " + rows);
                    }
                    this.hud.getElementConfig().showInternalValues = false;
                });
        this.tap(InputConstants.KEY_LSHIFT);
        this.waitTicks.accept(SETTLE_TICKS);
        this.thread.run(_ -> this.checkLabel("[Standing]", TextColor.GRAY));
        if (this.output != null) {
            this.thread.run(client -> client.gui.hud.getChat().clearMessages(false));
            this.waitTicks.accept(SETTLE_TICKS);
            this.thread.run(client -> this.saveFrame(client, "defaults"));
            this.screen("settings", SDLScancode.SDL_SCANCODE_KP_MINUS);
            this.screen("editor", SDLScancode.SDL_SCANCODE_KP_PLUS);
            this.screen("waypoints", InputConstants.KEY_U);
            this.captureElements();
        }
        final CompletableFuture<Void> saved =
                CompletableFuture.allOf(this.screenshots.toArray(CompletableFuture[]::new))
                        .orTimeout(10, TimeUnit.SECONDS);
        // A final GPU readback needs more frames. Fabric pauses the client between test actions.
        while (!saved.isDone()) {
            this.waitTicks.accept(1);
        }
        saved.join();
    }

    private static boolean atStart(final Minecraft client) {
        final var player = client.player;
        final var level = client.level;
        return player.getX() == 0.5
                && player.getY() == 4
                && player.getZ() == 0.5
                && player.getYRot() == 0
                && player.getXRot() == 12
                && level.getOverworldClockTime() == 6000
                && !level.isRaining()
                && level.getBiome(BlockPos.ZERO).is(Biomes.PLAINS)
                && level.getBlockState(BlockPos.ZERO).is(Blocks.BEDROCK)
                && level.getBlockState(new BlockPos(0, 1, 0)).is(Blocks.DIRT)
                && level.getBlockState(new BlockPos(0, 2, 0)).is(Blocks.DIRT)
                && level.getBlockState(new BlockPos(0, 3, 0)).is(Blocks.GRASS_BLOCK);
    }

    private void captureElements() {
        this.bounds.add("event\tleft\ttop\twidth\theight");
        final List<CoreSettings> hidden = new ArrayList<>();
        this.thread.run(
                _ -> {
                    for (var element : HudRenderer.REGISTERED_ELEMENTS) {
                        final CoreSettings settings = element.getElementConfig().getCoreSettings();
                        if (!settings.enabled) {
                            hidden.add(settings);
                            settings.enabled = true;
                        }
                    }
                });
        try {
            final ModConfig config = ConfigUtils.getConfig();
            this.serverThread.run(server -> commands(server, START));
            this.await("start", MovementScenario::atStart);
            this.element("position", config.positionHudConfig.coreSettings);
            this.element("performance", config.performanceHudConfig.coreSettings);
            this.element("network", config.networkHudConfig.coreSettings);
            this.element("dateTime", config.dateTimeHudConfig.coreSettings);
            this.element("entity", config.entityHudConfig.coreSettings);
            this.key(InputConstants.KEY_W, true);
            this.await("walking", client -> client.player.getZ() - client.player.zo > 0.2);
            this.element("motion", config.motionHudConfig.coreSettings);
            this.element("keystrokes", config.keystrokesHudConfig.coreSettings);
            this.key(InputConstants.KEY_W, false);
            this.await(
                    "stopped", client -> Math.abs(client.player.getZ() - client.player.zo) < 0.001);
            this.captureEquipment(config);
            this.captureTarget(config);
            this.captureWaypoint(config);
            this.captureFishing(config);
        } finally {
            this.thread.run(_ -> hidden.forEach(settings -> settings.enabled = false));
        }
    }

    private void captureEquipment(final ModConfig config) {
        this.serverThread.run(
                server ->
                        commands(
                                server,
                                START,
                                "setblock 0 5 3 stone",
                                "item replace entity @a inventory.1 with apple 3",
                                "item replace entity @a inventory.2 with apple 5",
                                "item replace entity @a armor.feet with iron_boots[damage=60]",
                                "item replace entity @a hotbar.0 with diamond_pickaxe",
                                "enchant @a silk_touch",
                                "item replace entity @a hotbar.1 with fishing_rod",
                                "effect give @a speed 120 1 true"));
        this.await(
                "equipment",
                client -> {
                    final var player = client.player;
                    final var boots = player.getItemBySlot(EquipmentSlot.FEET);
                    final var speed = player.getEffect(MobEffects.SPEED);
                    final var pick = player.getMainHandItem();
                    final var enchantments =
                            pick.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
                    final var silk =
                            client.level
                                    .registryAccess()
                                    .lookupOrThrow(Registries.ENCHANTMENT)
                                    .getOrThrow(Enchantments.SILK_TOUCH);
                    return atStart(client)
                            && player.getInventory().countItem(Items.APPLE) == 8
                            && player.getInventory().getItem(10).getCount() == 3
                            && player.getInventory().getItem(11).getCount() == 5
                            && boots.getItem() == Items.IRON_BOOTS
                            && boots.getDamageValue() == 60
                            && pick.getItem() == Items.DIAMOND_PICKAXE
                            && pick.getDamageValue() == 0
                            && enchantments.size() == 1
                            && enchantments.getLevel(silk) == 1
                            && speed != null
                            && speed.getAmplifier() == 1;
                });
        this.await(
                "stone",
                client ->
                        client.hitResult instanceof BlockHitResult block
                                && block.getBlockPos().equals(new BlockPos(0, 5, 3))
                                && client.level
                                        .getBlockState(block.getBlockPos())
                                        .is(Blocks.STONE));
        this.serverThread.run(
                server ->
                        commands(
                                server,
                                "summon item 0.5 4 0.5 {Item:{id:\"minecraft:snowball\",count:4}}"));
        this.await(
                "snowball pickup",
                client -> {
                    final var log = ModItemLogEvents.log();
                    return client.player.getInventory().countItem(Items.SNOWBALL) == 4
                            && log.size() > 0
                            && log.row(0).item() == Items.SNOWBALL
                            && log.row(0).delta() == 4;
                });
        this.element("itemLog", config.itemLogHudConfig.coreSettings);
        this.element("food", config.foodHudConfig.coreSettings);
        this.element("projectile", config.projectileHudConfig.coreSettings);
        this.element("armourInfo", config.armourInfoHudConfig.coreSettings);
        this.element("enchantInfo", config.enchantInfoHudConfig.coreSettings);
        this.element("statusEffect", config.statusEffectHudConfig.coreSettings);
    }

    private void captureTarget(final ModConfig config) {
        this.element("reach", config.reachHudConfig.coreSettings);
        this.serverThread.run(server -> commands(server, "setblock 0 5 3 air"));
        this.thread.run(client -> client.options.showSubtitles().set(true));
        this.waitTicks.accept(SETTLE_TICKS);
        this.serverThread.run(
                server ->
                        commands(
                                server,
                                "playsound minecraft:entity.cow.ambient neutral @a -3 4 6"));
        this.element("subtitles", config.subtitlesHudConfig.coreSettings);
        this.thread.run(client -> client.options.showSubtitles().set(false));
    }

    private void captureWaypoint(final ModConfig config) {
        final var settings = config.waypointConfig;
        final boolean names = settings.alwaysShowNames;
        this.thread.run(
                client -> {
                    settings.showInWorld = true;
                    settings.alwaysShowNames = true;
                    WaypointStore.current()
                            .orElseThrow()
                            .add(
                                    new Waypoint(
                                            "Base",
                                            new BlockPos(3, 4, 14),
                                            client.level.dimension().identifier().toString(),
                                            0xFF55FF));
                });
        try {
            this.waitTicks.accept(SETTLE_TICKS);
            this.holdFrame();
            this.thread.run(
                    client -> {
                        this.bounds.add("waypoints-world\t0\t0\t1920\t1080");
                        this.saveFrame(client, "waypoints-world");
                    });
        } finally {
            this.thread.run(
                    _ -> {
                        WaypointStore.current().orElseThrow().removeLast();
                        settings.showInWorld = false;
                        settings.alwaysShowNames = names;
                    });
        }
    }

    private void captureFishing(final ModConfig config) {
        this.serverThread.run(
                server -> commands(server, "fill -8 1 1 8 3 24 water", "tp @a 0.5 4 0.5 0 25"));
        this.tap(InputConstants.KEY_2);
        this.await(
                "fishing rod",
                client ->
                        client.player.getXRot() == 25
                                && client.player.getMainHandItem().getItem() == Items.FISHING_ROD
                                && client.level
                                        .getFluidState(new BlockPos(0, 3, 6))
                                        .is(FluidIds.WATER));
        this.thread.run(client -> KeyMapping.click(client.options.keyUse.getDefaultKey()));
        this.waitTicks.accept(SETTLE_TICKS);
        // The bobber can bounce clear of the surface after the initial splash. Hold the full
        // three-row panel, not the one-row "not in water" report or an in-flight cast.
        final CoreSettings settings = config.fishingHudConfig.coreSettings;
        final AtomicLong wetSince = new AtomicLong();
        this.await(
                "settled bobber in water",
                client -> {
                    final var hook = client.player.fishing;
                    final var box = HudSpace.corners(settings);
                    if (hook == null
                            || !client.level.getFluidState(hook.blockPosition()).is(FluidIds.WATER)
                            || !visible(settings)
                            || HudRenderer.linesWithin(client.font, box.bottom - box.top, settings)
                                    < 3) {
                        wetSince.set(0);
                        return false;
                    }
                    final long now = System.nanoTime();
                    wetSince.compareAndSet(0, now);
                    if (now - wetSince.get() < DISPLAY_NANOS) {
                        return false;
                    }
                    this.saveElement(client, "fishing", settings);
                    return true;
                });
    }

    private void await(final String name, final Predicate<Minecraft> ready) {
        final AtomicBoolean done = new AtomicBoolean();
        for (int tick = 0; tick < 100; tick++) {
            this.waitTicks.accept(1);
            this.thread.run(client -> done.set(ready.test(client)));
            if (done.get()) {
                return;
            }
        }
        throw new AssertionError("Client never received " + name);
    }

    private void element(final String name, final CoreSettings settings) {
        this.thread.run(
                client -> {
                    client.gui.hud.getChat().clearMessages(false);
                    client.gui.toastManager().clear();
                });
        this.await(name, _ -> visible(settings));
        this.holdFrame();
        this.thread.run(client -> this.saveElement(client, name, settings));
    }

    private void saveElement(
            final Minecraft client, final String name, final CoreSettings settings) {
        if (!visible(settings)) {
            throw new AssertionError(name + " disappeared during capture");
        }
        final var box = HudSpace.corners(settings);
        final int scale = client.getWindow().getGuiScale();
        this.bounds.add(
                "%s\t%d\t%d\t%d\t%d"
                        .formatted(
                                name,
                                box.left * scale,
                                box.top * scale,
                                (box.right - box.left) * scale,
                                (box.bottom - box.top) * scale));
        this.saveFrame(client, name);
    }

    private static boolean visible(final CoreSettings settings) {
        final var box = HudSpace.corners(settings);
        return settings.enabled
                && !settings.hasNoRoom
                && box != null
                && box.left >= 0
                && box.top >= 0
                && box.right > box.left
                && box.bottom > box.top
                && box.right <= HudRenderer.getScaledWidth()
                && box.bottom <= HudRenderer.getScaledHeight();
    }

    private void holdFrame() {
        // Fabric runs at most one tick per frame. NeoForge's ten-tick wait also requires three
        // rendered frames. Keep ticking in either case until the recorder has its sample window.
        final long start = System.nanoTime();
        this.waitTicks.accept(SETTLE_TICKS);
        while (System.nanoTime() - start < DISPLAY_NANOS) {
            this.waitTicks.accept(1);
        }
    }

    private void tap(final int code) {
        this.key(code, true);
        this.waitTicks.accept(1);
        this.key(code, false);
    }

    private void key(final int code, final boolean down) {
        this.thread.run(
                client -> {
                    final int symbol = SDLKeyboard.SDL_GetKeyFromScancode(code, (short) 0, false);
                    client.keyboardHandler.keyPress(
                            client.getWindow().handle(),
                            down ? InputConstants.PRESS : InputConstants.RELEASE,
                            new KeyEvent(code, symbol, 0, false));
                    this.event(
                            client,
                            InputConstants.Type.KEYBOARD.getOrCreate(code).getName()
                                    + (down ? " down" : " up"));
                });
    }

    private static String plain(final String text) {
        return text.replaceAll("[\u2000-\u2008]", "");
    }

    private void checkLabel(final String expected, final TextColor colour) {
        final var lines = this.hud.getLines();
        if (lines.size() != 1 || !plain(lines.getFirst().getString()).equals(expected)) {
            throw new AssertionError("Expected " + expected + ", got " + lines);
        }
        final var settings = this.hud.getElementConfig().coreSettings;
        final int base = HudRendererLib.getTextColour(settings);
        lines.getFirst()
                .visitWithoutResult(
                        (style, text) -> {
                            if (!text.isBlank() && !colour.equals(style.getColor())) {
                                throw new AssertionError(
                                        expected + ": expected " + colour + ", got " + text);
                            }
                            return Optional.empty();
                        },
                        Style.EMPTY.withColor(base & 0xffffff));
    }

    private void capture(final String name, final String expected, final TextColor colour) {
        this.waitTicks.accept(SETTLE_TICKS);
        this.thread.run(
                client -> {
                    this.checkLabel(expected, colour);
                    final Window window = client.getWindow();
                    final CoreSettings settings = this.hud.getElementConfig().coreSettings;
                    final var box =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    if (window.getGuiScale() != 3
                            || window.getWidth() != 1920
                            || window.getHeight() != 1080
                            || settings.hasNoRoom
                            || box.left != 5
                            || box.bottom != 355
                            || box.right - box.left
                                    != client.font.width(expected)
                                            + HudRenderer.textPadding(settings)
                            || box.bottom - box.top
                                    != HudRenderer.textBoxHeight(client.font, 1, settings)) {
                        throw new AssertionError(
                                "%s: unexpected Toggle Sprint bounds [%d,%d to %d,%d] at %dx%d scale %d"
                                        .formatted(
                                                name,
                                                box.left,
                                                box.top,
                                                box.right,
                                                box.bottom,
                                                window.getWidth(),
                                                window.getHeight(),
                                                window.getGuiScale()));
                    }
                    this.saveFrame(client, name);
                });
    }

    private void screen(final String name, final int key) {
        this.tap(key);
        this.waitTicks.accept(SETTLE_TICKS);
        this.thread.run(
                client -> {
                    if (client.gui.screen() == null) {
                        throw new AssertionError("Did not open " + name);
                    }
                    this.saveFrame(client, name);
                });
        this.tap(InputConstants.KEY_ESCAPE);
        this.waitTicks.accept(SETTLE_TICKS);
        this.thread.run(
                client -> {
                    if (client.gui.screen() != null) {
                        throw new AssertionError("Did not close " + name);
                    }
                });
    }

    private void saveFrame(final Minecraft client, final String name) {
        if (this.output == null) {
            return;
        }
        this.event(client, name);
        final CompletableFuture<Void> saved = new CompletableFuture<>();
        this.screenshots.add(saved);
        Screenshot.takeScreenshot(
                client.gameRenderer.mainRenderTarget(),
                image -> {
                    try (image) {
                        image.writeToFile(this.output.resolve(name + ".png"));
                        saved.complete(null);
                    } catch (IOException failure) {
                        saved.completeExceptionally(failure);
                    }
                });
    }

    private void event(final Minecraft client, final String event) {
        if (this.output != null) {
            final var player = client.player;
            this.events.add(
                    String.format(
                            Locale.ROOT,
                            "%d\t%d\t%s\t%.3f\t%.3f\t%.3f\t%.1f\t%.1f",
                            player.tickCount - this.startTick,
                            System.currentTimeMillis(),
                            event,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            player.getYRot(),
                            player.getXRot()));
        }
    }
}
