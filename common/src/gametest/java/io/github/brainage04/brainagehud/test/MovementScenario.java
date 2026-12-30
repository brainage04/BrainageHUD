package io.github.brainage04.brainagehud.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.hud.ToggleSprintHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLScancode;

/** Both loaders play the same keyboard sequence in a fresh flat world. */
public final class MovementScenario {
    @FunctionalInterface
    public interface IClientThread {
        void run(Consumer<Minecraft> action);
    }

    private static final String DIRECTORY = System.getenv("BRAINAGEHUD_MOVEMENT_DIR");
    private static final int SETTLE_TICKS = 10;
    private final IClientThread thread;
    private final BiConsumer<Integer, Integer> resize;
    private final IntConsumer waitTicks;
    private final List<CompletableFuture<Void>> screenshots = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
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
            final BiConsumer<Integer, Integer> resize,
            final IntConsumer waitTicks) {
        this.thread = thread;
        this.resize = resize;
        this.waitTicks = waitTicks;
        this.output = capturing() ? Path.of(DIRECTORY.strip()) : null;
    }

    /** A movement capture is a standalone run; normal GameTests still run every scenario. */
    static boolean capturing() {
        return DIRECTORY != null && !DIRECTORY.isBlank();
    }

    public static void prepare(final MinecraftServer server) {
        final var source = server.createCommandSourceStack().withSuppressedOutput();
        for (String command :
                List.of(
                        "gamerule advance_time false",
                        "gamerule advance_weather false",
                        "gamerule spawn_mobs false",
                        "weather clear",
                        "time set noon",
                        "gamemode survival @a",
                        "tp @a 0.5 -60 0.5 0 12")) {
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
                }
            } finally {
                this.resize.accept(this.width, this.height);
                this.thread.run(this::restore);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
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
        this.startTick = client.player.tickCount;
        this.event(client, "hold-mode");
    }

    private void restore(final Minecraft client) {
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
        }
        CompletableFuture.allOf(this.screenshots.toArray(CompletableFuture[]::new))
                .orTimeout(10, TimeUnit.SECONDS)
                .join();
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
                            new KeyEvent(code, symbol, 0));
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
        for (var span : lines.getFirst().toFlatList(Style.EMPTY.withColor(base & 0xffffff))) {
            if (!span.getString().isBlank() && !colour.equals(span.getStyle().getColor())) {
                throw new AssertionError(expected + ": expected " + colour + ", got " + span);
            }
        }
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
                    if (client.gui.screen() == null)
                        throw new AssertionError("Did not open " + name);
                    this.saveFrame(client, name);
                });
        this.tap(InputConstants.KEY_ESCAPE);
        this.waitTicks.accept(SETTLE_TICKS);
        this.thread.run(
                client -> {
                    if (client.gui.screen() != null)
                        throw new AssertionError("Did not close " + name);
                });
    }

    private void saveFrame(final Minecraft client, final String name) {
        if (this.output == null) return;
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
