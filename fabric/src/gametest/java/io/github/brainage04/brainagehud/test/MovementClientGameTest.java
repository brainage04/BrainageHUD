package io.github.brainage04.brainagehud.test;

import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.Difficulty;
import org.lwjgl.sdl.SDLVideo;

@SuppressWarnings("UnstableApiUsage")
public final class MovementClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isFilm()) {
            return;
        }
        try (var world =
                context.worldBuilder()
                        .setUseConsistentSettings(true)
                        .adjustSettings(
                                settings -> {
                                    settings.setDifficulty(Difficulty.PEACEFUL);
                                    settings.setGenerateStructures(false);
                                    settings.setSeed("1");
                                    settings.updateDimensions(
                                            (registries, _) ->
                                                    MovementScenario.dimensions(registries));
                                })
                        .create()) {
            world.getServer().runOnServer(MovementScenario::prepare);
            world.getConnection().waitForChunksDownload();
            final MovementScenario scenario =
                    new MovementScenario(
                            action -> context.runOnClient(action::accept),
                            action -> world.getServer().runOnServer(action::accept),
                            (width, height) -> {
                                if (!MovementScenario.capturing()) {
                                    context.getInput().resizeWindow(width, height);
                                    return;
                                }
                                context.runOnClient(
                                        client -> {
                                            final var window = client.getWindow();
                                            window.setWindowed(width, height);
                                            SDLVideo.SDL_SetWindowPosition(window.handle(), 0, 0);
                                        });
                                context.waitTicks(5);
                            },
                            context::waitTicks);
            // The recorder draws its own heading even outside films. Leave it out of reference
            // frames.
            final String property = GameTestRecorderEnvironment.ENABLED_PROPERTY;
            final String previous =
                    MovementScenario.capturing() ? System.clearProperty(property) : null;
            try {
                scenario.run();
            } finally {
                if (previous != null) {
                    System.setProperty(property, previous);
                }
            }
        }
    }
}
