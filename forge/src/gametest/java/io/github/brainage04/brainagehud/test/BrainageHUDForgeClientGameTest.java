package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.waypoint.Waypoint;
import io.github.brainage04.brainagehud.waypoint.WaypointStore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import me.shedaniel.autoconfig.AutoConfigClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.sdl.SDLVideo;

@Mod.EventBusSubscriber(
        modid = BrainageHUD.MOD_ID,
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BrainageHUDForgeClientGameTest {
    private static final AtomicLong TICKS = new AtomicLong();
    private static final AtomicLong FRAMES = new AtomicLong();
    private static boolean worldRequested;
    private static boolean started;

    private BrainageHUDForgeClientGameTest() {}

    @SubscribeEvent
    public static void frame(final TickEvent.RenderTickEvent.Post event) {
        FRAMES.incrementAndGet();
    }

    @SubscribeEvent
    public static void tick(final TickEvent.ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("minecraftmodconventions.forgeClientGameTest")) {
            return;
        }
        TICKS.incrementAndGet();
        final Minecraft client = Minecraft.getInstance();
        try {
            if (!worldRequested && client.gui.screen() != null) {
                worldRequested = true;
                final LevelSettings settings =
                        new LevelSettings(
                                "BrainageHUD GameTest",
                                GameType.CREATIVE,
                                new LevelSettings.DifficultySettings(
                                        Difficulty.PEACEFUL, false, false),
                                true,
                                WorldDataConfiguration.DEFAULT);
                client.createWorldOpenFlows()
                        .createFreshLevel(
                                "brainagehud-client-gametest",
                                settings,
                                new WorldOptions(1L, false, false),
                                MovementScenario::dimensions,
                                client.gui.screen());
            }
            if (!started
                    && client.player != null
                    && client.level != null
                    && client.gui.screen() == null) {
                started = true;
                Thread.ofVirtual().name("brainagehud-client-gametest").start(() -> run(client));
            }
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    private static void checkSubtitles(final Minecraft client) {
        final List<String> faults = new ArrayList<>();
        onClient(client, () -> SubtitlesScenario.forgetSwitch(client));
        waitTicks(5);
        onClient(client, () -> faults.addAll(SubtitlesScenario.checkSwitchedOn(client)));
        for (int scale = 2; scale <= 4; scale++) {
            final int guiScale = scale;
            onClient(
                    client,
                    () -> {
                        // film-setting: every GUI size is checked, outside recordings
                        client.options.guiScale().set(guiScale);
                        client.resizeGui();
                    });
            waitTicks(5);
            onClient(client, () -> SubtitlesScenario.play(client));
            waitTicks(5);
            onClient(client, () -> faults.addAll(SubtitlesScenario.check(client, 1)));
        }
        // a player who switches them off keeps them off
        onClient(client, () -> client.options.showSubtitles().set(false));
        waitTicks(5);
        onClient(
                client,
                () -> {
                    if (client.options.showSubtitles().get()) {
                        faults.add("Show Subtitles is switched on again");
                    }
                });
        if (!faults.isEmpty()) {
            throw new AssertionError(String.join("\n", faults));
        }
    }

    private static void checkConfigAndWaypoints(final Minecraft client) {
        onClient(
                client,
                () -> {
                    final var modInfo =
                            ModList.getModContainerById(BrainageHUD.MOD_ID)
                                    .orElseThrow()
                                    .getModInfo();
                    final var factory =
                            ConfigScreenHandler.getScreenFactoryFor(modInfo).orElseThrow();
                    final Screen configScreen = factory.apply(client, null);
                    if (configScreen == null
                            || !configScreen
                                    .getClass()
                                    .getName()
                                    .startsWith("me.shedaniel.clothconfig2.")) {
                        throw new AssertionError(
                                "Forge ConfigScreenFactory did not build Cloth Config screen: "
                                        + configScreen);
                    }
                    client.setScreenAndShow(
                            AutoConfigClient.getConfigScreen(ModConfig.class, null).get());
                });
        waitTicks(4);
        onClient(
                client,
                () -> {
                    client.setScreenAndShow(null);
                    final var waypointConfig = ConfigUtils.getConfig().waypointConfig;
                    waypointConfig.showInWorld = true;
                    waypointConfig.showLabels = true;
                    waypointConfig.showBeams = true;
                    waypointConfig.showMarkers = true;
                    WaypointStore.current()
                            .orElseThrow()
                            .add(
                                    new Waypoint(
                                            "ForgeBase",
                                            new BlockPos(3, 4, 14),
                                            client.level.dimension().identifier().toString(),
                                            0xFF55FF));
                });
        waitTicks(6);
        onClient(client, () -> WaypointStore.current().orElseThrow().removeLast());
    }

    private static void run(final Minecraft client) {
        try {
            if (!MovementScenario.capturing()) {
                checkSubtitles(client);
            }
            final var server = client.getSingleplayerServer();
            server.submit(() -> MovementScenario.prepare(server)).get(30, TimeUnit.SECONDS);
            waitTicks(10);
            new MovementScenario(
                            action -> onClient(client, () -> action.accept(client)),
                            action ->
                                    server.submit(() -> action.accept(server))
                                            .orTimeout(30, TimeUnit.SECONDS)
                                            .join(),
                            (width, height) -> resize(client, width, height),
                            BrainageHUDForgeClientGameTest::waitTicks)
                    .run();
            checkConfigAndWaypoints(client);
            BrainageHUD.LOGGER.info("FORGE_CLIENT_GAMETEST_PASS");
            client.execute(client::stop);
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    private static void resize(final Minecraft client, final int width, final int height) {
        onClient(
                client,
                () -> {
                    final var window = client.getWindow();
                    window.setWindowed(width, height);
                    // Keep the bottom-left HUD on the display when growing from the title screen.
                    SDLVideo.SDL_SetWindowPosition(window.handle(), 0, 0);
                });
    }

    private static void onClient(final Minecraft client, final Runnable action) {
        final CompletableFuture<Void> completed = CompletableFuture.runAsync(action, client);
        try {
            completed.get(30, TimeUnit.SECONDS);
        } catch (Exception failure) {
            throw new AssertionError("Client action failed", failure);
        }
    }

    private static void waitTicks(final int ticks) {
        final long target = TICKS.get() + ticks;
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        final boolean recording = ticks >= 10 && MovementScenario.capturing();
        final long firstFrame = FRAMES.get() + 3;
        long visibleSince = 0;
        while (true) {
            if (recording && visibleSince == 0 && FRAMES.get() >= firstFrame) {
                visibleSince = System.nanoTime();
            }
            if (TICKS.get() >= target
                    && (!recording
                            || (visibleSince != 0
                                    && System.nanoTime() - visibleSince
                                            >= TimeUnit.MILLISECONDS.toNanos(250)))) {
                return;
            }
            if (System.nanoTime() >= deadline) {
                throw new AssertionError("Client ticks or rendering stalled");
            }
            try {
                Thread.sleep(5);
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Client test interrupted", failure);
            }
        }
    }

    private static void fail(final Throwable failure) {
        BrainageHUD.LOGGER.error("BRAINAGEHUD_FORGE_CLIENT_GAMETEST_FAIL", failure);
        System.exit(1);
    }
}
