package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.BrainageHUD;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = BrainageHUD.MOD_ID, value = Dist.CLIENT)
public final class BrainageHUDNeoForgeClientGameTest {
    private static final AtomicLong TICKS = new AtomicLong();
    private static boolean worldRequested;
    private static boolean started;

    private BrainageHUDNeoForgeClientGameTest() {}

    @SubscribeEvent
    public static void tick(final ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("minecraftmodconventions.neoForgeClientGameTest")) {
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
                                new WorldOptions(0L, false, false),
                                registries ->
                                        registries
                                                .lookupOrThrow(Registries.WORLD_PRESET)
                                                .getOrThrow(WorldPresets.FLAT)
                                                .value()
                                                .createWorldDimensions(),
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

    private static void run(final Minecraft client) {
        try {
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
            BrainageHUD.LOGGER.info("NEOFORGE_CLIENT_GAMETEST_PASS");
            client.execute(client::stop);
        } catch (Throwable failure) {
            fail(failure);
        }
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
        while (TICKS.get() < target) {
            if (System.nanoTime() >= deadline) {
                throw new AssertionError("Client ticks stalled");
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
        BrainageHUD.LOGGER.error("BRAINAGEHUD_NEOFORGE_CLIENT_GAMETEST_FAIL", failure);
        System.exit(1);
    }
}
