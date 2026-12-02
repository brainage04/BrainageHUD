package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class MotionHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = -5;
    private static final int DEFAULT_Y = 200;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings("Motion HUD", false, DEFAULT_X, DEFAULT_Y, ElementAnchor.TOP_RIGHT);

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int decimalPlaces = 2;

    public boolean showAxes = true;
    public boolean showHorizontalSpeed = true;
    @ConfigEntry.Gui.Tooltip public boolean showBlocksPerTick = false;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
