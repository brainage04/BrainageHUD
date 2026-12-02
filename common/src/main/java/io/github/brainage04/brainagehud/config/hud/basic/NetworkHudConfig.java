package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class NetworkHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = 5;
    private static final int DEFAULT_Y = 116;
    public static final int MIN_PING_TICK_INTERVAL = 1;
    public static final int MAX_PING_TICK_INTERVAL = 20;
    public static final int DEFAULT_PING_TICK_INTERVAL = 10;
    public static final int MIN_PING_INTERVALS_TRACKED = 1;
    public static final int MAX_PING_INTERVALS_TRACKED = 30;
    public static final int DEFAULT_PING_INTERVALS_TRACKED = 3;
    public static final int MIN_TPS_INTERVALS_TRACKED = 1;
    public static final int MAX_TPS_INTERVALS_TRACKED = 30;
    public static final int DEFAULT_TPS_INTERVALS_TRACKED = 3;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings("Network HUD", true, DEFAULT_X, DEFAULT_Y, ElementAnchor.TOP_LEFT);

    public boolean showPing = true;

    @ConfigEntry.BoundedDiscrete(min = MIN_PING_TICK_INTERVAL, max = MAX_PING_TICK_INTERVAL)
    public int updatePingTickInterval = DEFAULT_PING_TICK_INTERVAL;

    @ConfigEntry.BoundedDiscrete(min = MIN_PING_INTERVALS_TRACKED, max = MAX_PING_INTERVALS_TRACKED)
    public int pingIntervalsTracked = DEFAULT_PING_INTERVALS_TRACKED;

    public boolean showTps = true;
    @ConfigEntry.Gui.Tooltip public boolean colourValues = true;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = MIN_TPS_INTERVALS_TRACKED, max = MAX_TPS_INTERVALS_TRACKED)
    public int tpsIntervalsTracked = DEFAULT_TPS_INTERVALS_TRACKED;

    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int tpsDecimalPlaces = 1;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
