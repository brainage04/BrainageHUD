package io.github.brainage04.brainagehud.config.core;

import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.hud.basic.DateTimeHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.EntityHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.FishingHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.FoodHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.MotionHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.NetworkHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.PerformanceHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.ProjectileHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.ReachHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.StatusEffectHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.SubtitlesHudConfig;
import io.github.brainage04.brainagehud.config.hud.basic.ToggleSprintHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.armour_info.ArmourInfoHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.enchant_info.EnchantInfoHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.item_log.ItemLogHudConfig;
import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.KeystrokesHudConfig;
import io.github.brainage04.brainagehud.config.other.EnchantInfoConfig;
import io.github.brainage04.brainagehud.config.other.QualityOfLifeConfig;
import io.github.brainage04.brainagehud.config.other.WaypointConfig;
import io.github.brainage04.brainagehud.shared.HudNumbers;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
@Config(name = BrainageHUD.MOD_ID)
public class ModConfig implements ConfigData {
    @ConfigEntry.Gui.CollapsibleObject
    public QualityOfLifeConfig qualityOfLifeConfig = new QualityOfLifeConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public EnchantInfoConfig enchantInfoConfig = new EnchantInfoConfig();

    @ConfigEntry.Gui.CollapsibleObject public WaypointConfig waypointConfig = new WaypointConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public DateTimeHudConfig dateTimeHudConfig = new DateTimeHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public EntityHudConfig entityHudConfig = new EntityHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public FishingHudConfig fishingHudConfig = new FishingHudConfig();

    @ConfigEntry.Gui.CollapsibleObject public FoodHudConfig foodHudConfig = new FoodHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public MotionHudConfig motionHudConfig = new MotionHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public NetworkHudConfig networkHudConfig = new NetworkHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public PerformanceHudConfig performanceHudConfig = new PerformanceHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public PositionHudConfig positionHudConfig = new PositionHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public ProjectileHudConfig projectileHudConfig = new ProjectileHudConfig();

    @ConfigEntry.Gui.CollapsibleObject public ReachHudConfig reachHudConfig = new ReachHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public StatusEffectHudConfig statusEffectHudConfig = new StatusEffectHudConfig();

    @ConfigEntry.Gui.CollapsibleObject @ConfigEntry.Gui.Tooltip
    public SubtitlesHudConfig subtitlesHudConfig = new SubtitlesHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public ToggleSprintHudConfig toggleSprintHudConfig = new ToggleSprintHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public ArmourInfoHudConfig armourInfoHudConfig = new ArmourInfoHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public EnchantInfoHudConfig enchantInfoHudConfig = new EnchantInfoHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public KeystrokesHudConfig keystrokesHudConfig = new KeystrokesHudConfig();

    @ConfigEntry.Gui.CollapsibleObject
    public ItemLogHudConfig itemLogHudConfig = new ItemLogHudConfig();

    @Override
    public void validatePostLoad() {
        this.qualityOfLifeConfig.fullbright =
                Math.clamp(this.qualityOfLifeConfig.fullbright, -1.0F, 1.0F);

        this.networkHudConfig.updatePingTickInterval =
                Math.clamp(
                        this.networkHudConfig.updatePingTickInterval,
                        ConfigDefaults.NETWORK_HUD_MIN_PING_TICK_INTERVAL,
                        ConfigDefaults.NETWORK_HUD_MAX_PING_TICK_INTERVAL);
        this.networkHudConfig.pingIntervalsTracked =
                Math.clamp(
                        this.networkHudConfig.pingIntervalsTracked,
                        ConfigDefaults.NETWORK_HUD_MIN_PING_INTERVALS_TRACKED,
                        ConfigDefaults.NETWORK_HUD_MAX_PING_INTERVALS_TRACKED);
        this.networkHudConfig.tpsIntervalsTracked =
                Math.clamp(
                        this.networkHudConfig.tpsIntervalsTracked,
                        ConfigDefaults.NETWORK_HUD_MIN_TPS_INTERVALS_TRACKED,
                        ConfigDefaults.NETWORK_HUD_MAX_TPS_INTERVALS_TRACKED);
        this.networkHudConfig.tpsDecimalPlaces =
                clampDecimalPlaces(this.networkHudConfig.tpsDecimalPlaces);

        this.positionHudConfig.positionDecimalPlaces =
                clampDecimalPlaces(this.positionHudConfig.positionDecimalPlaces);
        this.positionHudConfig.rotationDecimalPlaces =
                clampDecimalPlaces(this.positionHudConfig.rotationDecimalPlaces);
        this.reachHudConfig.decimalPlaces = clampDecimalPlaces(this.reachHudConfig.decimalPlaces);
        this.motionHudConfig.decimalPlaces = clampDecimalPlaces(this.motionHudConfig.decimalPlaces);
        this.armourInfoHudConfig.durabilityDecimalPlaces =
                clampDecimalPlaces(this.armourInfoHudConfig.durabilityDecimalPlaces);

        this.waypointConfig.labelScalePercent =
                Math.clamp(
                        this.waypointConfig.labelScalePercent,
                        ConfigDefaults.WAYPOINT_MIN_LABEL_SCALE_PERCENT,
                        ConfigDefaults.WAYPOINT_MAX_LABEL_SCALE_PERCENT);
        this.itemLogHudConfig.scalePercent =
                Math.clamp(
                        this.itemLogHudConfig.scalePercent,
                        ConfigDefaults.ITEM_LOG_HUD_MIN_SCALE_PERCENT,
                        ConfigDefaults.ITEM_LOG_HUD_MAX_SCALE_PERCENT);
        this.itemLogHudConfig.fadeSeconds =
                Math.clamp(
                        this.itemLogHudConfig.fadeSeconds,
                        ConfigDefaults.ITEM_LOG_HUD_MIN_FADE_SECONDS,
                        ConfigDefaults.ITEM_LOG_HUD_MAX_FADE_SECONDS);
        this.itemLogHudConfig.maxEntries =
                Math.clamp(
                        this.itemLogHudConfig.maxEntries,
                        ConfigDefaults.ITEM_LOG_HUD_MIN_MAX_ENTRIES,
                        ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES);
        this.keystrokesHudConfig.keyBackdropOpacity =
                Math.clamp(
                        this.keystrokesHudConfig.keyBackdropOpacity,
                        ConfigDefaults.KEYSTROKES_HUD_MIN_KEY_BACKDROP_OPACITY,
                        ConfigDefaults.KEYSTROKES_HUD_MAX_KEY_BACKDROP_OPACITY);

        final List<String> blacklisted = this.enchantInfoConfig.blacklistedEnchantmentIds;
        if (blacklisted == null) {
            this.enchantInfoConfig.blacklistedEnchantmentIds =
                    new EnchantInfoConfig().blacklistedEnchantmentIds;
        } else if (blacklisted.stream().anyMatch(java.util.Objects::isNull)) {
            // RepairingSerializer keeps nulls inside lists, and the query command would trip on
            // one.
            final List<String> clean = new ArrayList<>(blacklisted.size());
            for (final String id : blacklisted) {
                if (id != null) {
                    clean.add(id);
                }
            }
            this.enchantInfoConfig.blacklistedEnchantmentIds = clean;
        }
    }

    private static int clampDecimalPlaces(final int decimalPlaces) {
        return Math.clamp(decimalPlaces, 0, HudNumbers.MAX_DECIMAL_PLACES);
    }
}
