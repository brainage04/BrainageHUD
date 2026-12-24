package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class DateTimeHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.DATE_TIME_HUD,
                            true,
                            ConfigDefaults.RIGHT_STACK_X,
                            ConfigDefaults.STACK_Y,
                            EnumElementAnchor.TOP_RIGHT)
                    .linkedTo(ConfigDefaults.KEYSTROKES_HUD, EnumLinkSide.BELOW);

    @ConfigEntry.Gui.Tooltip public boolean showDate = true;
    public boolean showTime = true;
    @ConfigEntry.Gui.Tooltip public boolean twelveHourFormat = true;
    @ConfigEntry.Gui.Tooltip public boolean showTimezone = true;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
