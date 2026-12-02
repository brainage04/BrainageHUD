package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ToggleSprintHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = 5;
    private static final int DEFAULT_Y = -5;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Toggle Sprint HUD", true, DEFAULT_X, DEFAULT_Y, ElementAnchor.BOTTOM_LEFT);

    @ConfigEntry.Gui.Tooltip public boolean showInternalValues = false;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
