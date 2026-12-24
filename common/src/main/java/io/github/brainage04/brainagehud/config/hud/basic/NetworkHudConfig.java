package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class NetworkHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.NETWORK_HUD,
                            true,
                            ConfigDefaults.LEFT_STACK_X,
                            ConfigDefaults.STACK_Y,
                            EnumElementAnchor.TOP_LEFT,
                            EnumNumberSpacingOverride.SPACES)
                    .linkedTo(ConfigDefaults.PERFORMANCE_HUD, EnumLinkSide.BELOW);

    public boolean showPing = true;

    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.NETWORK_HUD_MIN_PING_TICK_INTERVAL,
            max = ConfigDefaults.NETWORK_HUD_MAX_PING_TICK_INTERVAL)
    public int updatePingTickInterval = ConfigDefaults.NETWORK_HUD_DEFAULT_PING_TICK_INTERVAL;

    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.NETWORK_HUD_MIN_PING_INTERVALS_TRACKED,
            max = ConfigDefaults.NETWORK_HUD_MAX_PING_INTERVALS_TRACKED)
    public int pingIntervalsTracked = ConfigDefaults.NETWORK_HUD_DEFAULT_PING_INTERVALS_TRACKED;

    public boolean showTps = true;
    @ConfigEntry.Gui.Tooltip public boolean colourValues = true;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.NETWORK_HUD_MIN_TPS_INTERVALS_TRACKED,
            max = ConfigDefaults.NETWORK_HUD_MAX_TPS_INTERVALS_TRACKED)
    public int tpsIntervalsTracked = ConfigDefaults.NETWORK_HUD_DEFAULT_TPS_INTERVALS_TRACKED;

    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int tpsDecimalPlaces = 1;

    public NetworkHudConfig() {
        this.coreSettings.elementOverrides.lines.with("ping").with("tps");
    }

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
