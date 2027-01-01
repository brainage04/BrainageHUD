package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.shared.HudNumbers;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ReachHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    ConfigDefaults.REACH_HUD,
                    true,
                    ConfigDefaults.REACH_HUD_DEFAULT_X,
                    ConfigDefaults.REACH_HUD_DEFAULT_Y,
                    EnumElementAnchor.CENTER);

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = HudNumbers.MAX_DECIMAL_PLACES)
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
