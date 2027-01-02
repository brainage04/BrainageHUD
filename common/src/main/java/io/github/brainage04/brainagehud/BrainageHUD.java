package io.github.brainage04.brainagehud;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.core.ModConfigSerializer;
import io.github.brainage04.brainagehud.config.hud.basic.StatusEffectHudConfig;
import io.github.brainage04.brainagehud.hud.DateTimeHud;
import io.github.brainage04.brainagehud.hud.EntityHud;
import io.github.brainage04.brainagehud.hud.FishingHud;
import io.github.brainage04.brainagehud.hud.FoodHud;
import io.github.brainage04.brainagehud.hud.MotionHud;
import io.github.brainage04.brainagehud.hud.NetworkHud;
import io.github.brainage04.brainagehud.hud.PerformanceHud;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.hud.ProjectileHud;
import io.github.brainage04.brainagehud.hud.ReachHud;
import io.github.brainage04.brainagehud.hud.StatusEffectHud;
import io.github.brainage04.brainagehud.hud.SubtitlesHud;
import io.github.brainage04.brainagehud.hud.ToggleSprintHud;
import io.github.brainage04.brainagehud.hud.custom.ArmourInfoHud;
import io.github.brainage04.brainagehud.hud.custom.EnchantInfoHud;
import io.github.brainage04.brainagehud.hud.custom.ItemLogHud;
import io.github.brainage04.brainagehud.hud.custom.KeystrokesHud;
import io.github.brainage04.brainagehud.keys.ModKeys;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import org.lwjgl.sdl.SDLScancode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BrainageHUD {
    public static final String MOD_ID = "brainagehud";
    public static final String MOD_NAME = "BrainageHUD";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile boolean initialized;

    public static void initialize() {
        LOGGER.info(MOD_NAME + " initialising...");

        HudRendererLib.register(ModConfig.class, ModConfigSerializer.factory());

        HudRendererLib.registerConfigCommand(ModConfig.class, MOD_ID);
        HudRendererLib.registerConfigKey(
                ModConfig.class, SDLScancode.SDL_SCANCODE_KP_MINUS, MOD_ID, MOD_NAME);
        ModKeys.initialize();

        // an element comes after the one that it hangs on
        HudRendererLib.registerHudElement(new PositionHud());
        HudRendererLib.registerHudElement(new PerformanceHud());
        HudRendererLib.registerHudElement(new NetworkHud());
        HudRendererLib.registerHudElement(new StatusEffectHud());

        HudRendererLib.registerHudElement(new KeystrokesHud());
        HudRendererLib.registerHudElement(new DateTimeHud());
        HudRendererLib.registerHudElement(new ItemLogHud());
        HudRendererLib.registerHudElement(new EnchantInfoHud());

        // the lists stand on it where they would meet
        HudRendererLib.registerHudElement(new ArmourInfoHud());
        HudRendererLib.registerHudElement(new ProjectileHud());
        HudRendererLib.registerHudElement(new FoodHud());
        HudRendererLib.registerHudElement(new EntityHud());
        HudRendererLib.registerHudElement(new MotionHud());
        final SubtitlesHud subtitles = new SubtitlesHud();
        HudRendererLib.registerHudElement(subtitles);
        HudRendererLib.platform().registerEndClientTick(subtitles::tick);

        HudRendererLib.registerHudElement(new ReachHud());
        HudRendererLib.registerHudElement(new FishingHud());

        HudRendererLib.registerHudElement(new ToggleSprintHud());
        HudRendererLib.registerVanillaStatusEffectsHider(
                () -> {
                    final StatusEffectHudConfig config =
                            ConfigUtils.getConfig().statusEffectHudConfig;
                    return config.coreSettings.enabled && config.hideVanillaStatusEffects;
                });

        initialized = true;

        LOGGER.info(MOD_NAME + " initialised.");
    }

    public static boolean isInitialized() {
        return initialized;
    }
}
