package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.screen.WaypointEditScreen;
import io.github.brainage04.brainagehud.screen.WaypointsScreen;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.UiChecks;
import java.util.List;
import java.util.function.Consumer;
import me.shedaniel.autoconfig.AutoConfigClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;

/** Gives every screen and every HUD element to UiChecks, with something to show in each of them. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class UiChecksClientGameTest implements FabricClientGameTest {
    private static final int SETTLE_TICKS = 60;

    private static final List<String> SETUP =
            List.of(
                    "gamerule spawn_mobs false",
                    "clear @a",
                    "give @a diamond_pickaxe[damage=5]",
                    "item replace entity @a armor.head with iron_helmet[damage=60]",
                    "item replace entity @a armor.chest with iron_chestplate[damage=150]",
                    "item replace entity @a armor.legs with iron_leggings[damage=150]",
                    "item replace entity @a armor.feet with iron_boots[damage=190]",
                    "effect give @a speed infinite 1",
                    "effect give @a luck infinite",
                    "tp @a 128.5 -60 -1208.5 135 60",
                    "give @a arrow 145",
                    "give @a ender_pearl 12",
                    "give @a cooked_beef 26",
                    "give @a golden_apple 3",
                    "summon cow 120 -60 -1200 {NoAI:1b}");

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (ClientGameTestRecordingSession.isEnabled()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "BrainageHUD UI checks",
                server -> {
                    SETUP.forEach(server::runCommand);
                    context.waitTicks(SETTLE_TICKS);
                    check(context, server::runCommand);
                });
    }

    private static void check(
            final ClientGameTestContext context, final Consumer<String> commands) {
        final UiChecks checks =
                UiChecks.forMod(BrainageHUD.MOD_ID)
                        .screen("Waypoints", () -> new WaypointsScreen(null))
                        .screen("Create waypoint", () -> new WaypointEditScreen(null, null))
                        .screen(
                                "Settings",
                                () -> AutoConfigClient.getConfigScreen(ModConfig.class, null).get())
                        .changeNumbers(_ -> commands.accept("tp @a 1234.5 -60 -1234.5 100 60"))
                        .changeNumbers(_ -> commands.accept("tp @a 128.5 -60 -1208.5 135 60"));
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings settings = element.getElementConfig().getCoreSettings();
            if (settings.enabled) {
                checks.hud(
                        settings.elementName,
                        graphics -> element.extractRenderState(graphics, DeltaTracker.ONE));
            }
        }
        checks.run(context);
    }
}
