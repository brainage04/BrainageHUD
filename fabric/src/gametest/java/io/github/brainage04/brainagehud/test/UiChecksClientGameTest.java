package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.hud.custom.item_log.ItemLogHudConfig;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.screen.WaypointEditScreen;
import io.github.brainage04.brainagehud.screen.WaypointsScreen;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.UiChecks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import me.shedaniel.autoconfig.AutoConfigClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;

@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class UiChecksClientGameTest implements FabricClientGameTest {
    private static final int SETTLE_TICKS = 60;
    private static final float LOOK_AT_FEET = 60;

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
                    final List<CoreSettings> hidden = new ArrayList<>();
                    for (var element : HudRenderer.REGISTERED_ELEMENTS) {
                        final CoreSettings settings = element.getElementConfig().getCoreSettings();
                        if (!settings.enabled) {
                            hidden.add(settings);
                        }
                    }
                    final ItemLogHudConfig itemLog = ConfigUtils.getConfig().itemLogHudConfig;
                    final int fadeSeconds = itemLog.fadeSeconds;
                    try {
                        context.runOnClient(
                                _ -> {
                                    hidden.forEach(settings -> settings.enabled = true);
                                    itemLog.fadeSeconds =
                                            ConfigDefaults.ITEM_LOG_HUD_MAX_FADE_SECONDS;
                                });
                        SETUP.forEach(server::runCommand);
                        context.waitTicks(SETTLE_TICKS);
                        checkEverything(context, server::runCommand);
                        checkFishing(context, server::runCommand);
                    } finally {
                        context.runOnClient(
                                _ -> {
                                    hidden.forEach(settings -> settings.enabled = false);
                                    itemLog.fadeSeconds = fadeSeconds;
                                });
                    }
                });
    }

    private static void checkEverything(
            final ClientGameTestContext context, final Consumer<String> commands) {
        final UiChecks checks =
                UiChecks.forMod(BrainageHUD.MOD_ID)
                        .screen("Waypoints", () -> new WaypointsScreen(null))
                        .screen("Create waypoint", () -> new WaypointEditScreen(null, null))
                        .screen(
                                "Settings",
                                () -> AutoConfigClient.getConfigScreen(ModConfig.class, null).get())
                        // The arrows also give the Item Log HUD new entries in each window size.
                        .changeNumbers(
                                _ -> {
                                    commands.accept("tp @a 1234.5 -60 -1234.5 135 60");
                                    commands.accept("give @a arrow 9");
                                })
                        .changeNumbers(
                                _ -> {
                                    commands.accept("tp @a 128.5 -60 -1208.5 135 60");
                                    commands.accept("clear @a arrow 9");
                                });
        addElements(checks).run(context);
    }

    /** The Fishing HUD needs a bobber, which the teleports of the other checks remove. */
    private static void checkFishing(
            final ClientGameTestContext context, final Consumer<String> commands) {
        commands.accept("tp @a 100.5 -60 100.5 0 20");
        commands.accept("item replace entity @a weapon.mainhand with fishing_rod");
        context.waitTicks(SETTLE_TICKS);
        commands.accept("fill 93 -61 103 108 -61 118 water");
        context.waitTicks(SETTLE_TICKS);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                client -> {
                    client.player.setXRot(LOOK_AT_FEET);
                    if (new FishingHud().getLines().isEmpty()) {
                        throw new AssertionError("The Fishing HUD has nothing to show");
                    }
                });
        addElements(UiChecks.forMod(BrainageHUD.MOD_ID + "-fishing")).run(context);
    }

    private static UiChecks addElements(final UiChecks checks) {
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            checks.hud(
                    element.getElementConfig().getCoreSettings().elementName,
                    graphics -> element.extractRenderState(graphics, DeltaTracker.ONE));
        }
        return checks;
    }
}
