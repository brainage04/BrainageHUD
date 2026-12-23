package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class PerformanceHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Performance HUD",
                    true,
                    ConfigDefaults.PERFORMANCE_HUD_DEFAULT_X,
                    ConfigDefaults.PERFORMANCE_HUD_DEFAULT_Y,
                    EnumElementAnchor.TOP_LEFT);

    public boolean showFps = true;

    public boolean showPing = true;

    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.PERFORMANCE_HUD_MIN_PING_TICK_INTERVAL,
            max = ConfigDefaults.PERFORMANCE_HUD_MAX_PING_TICK_INTERVAL)
    public int updatePingTickInterval = ConfigDefaults.PERFORMANCE_HUD_DEFAULT_PING_TICK_INTERVAL;

    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.PERFORMANCE_HUD_MIN_PING_INTERVALS_TRACKED,
            max = ConfigDefaults.PERFORMANCE_HUD_MAX_PING_INTERVALS_TRACKED)
    public int pingIntervalsTracked = ConfigDefaults.PERFORMANCE_HUD_DEFAULT_PING_INTERVALS_TRACKED;

    public boolean showTps = true;
    @ConfigEntry.Gui.Tooltip public boolean colourValues = true;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.PERFORMANCE_HUD_MIN_TPS_INTERVALS_TRACKED,
            max = ConfigDefaults.PERFORMANCE_HUD_MAX_TPS_INTERVALS_TRACKED)
    public int tpsIntervalsTracked = ConfigDefaults.PERFORMANCE_HUD_DEFAULT_TPS_INTERVALS_TRACKED;

    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int tpsDecimalPlaces = 1;

    public boolean showRamUsage = false;
    public boolean showCpuUsage = false;
    @ConfigEntry.Gui.Tooltip public boolean showGpuUsage = false;
    @ConfigEntry.Gui.Tooltip public boolean showGpuFrameTime = false;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
