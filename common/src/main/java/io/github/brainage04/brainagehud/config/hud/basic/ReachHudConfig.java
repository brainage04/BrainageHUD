package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ReachHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = 0;
    private static final int DEFAULT_Y = 30;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings("Reach HUD", true, DEFAULT_X, DEFAULT_Y, ElementAnchor.CENTER);

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int decimalPlaces = 2;

    public boolean showName = true;
    public boolean showCoordinates = true;
    @ConfigEntry.Gui.Tooltip public boolean updateOnAttackClick = false;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
