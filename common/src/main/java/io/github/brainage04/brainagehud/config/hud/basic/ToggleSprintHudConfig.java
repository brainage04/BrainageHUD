package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ToggleSprintHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Toggle Sprint HUD",
                    true,
                    ConfigDefaults.TOGGLE_SPRINT_HUD_DEFAULT_X,
                    ConfigDefaults.TOGGLE_SPRINT_HUD_DEFAULT_Y,
                    EnumElementAnchor.BOTTOM_LEFT,
                    EnumNumberSpacingOverride.SPACES,
                    EnumTextAlignmentOverride.EDGES);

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
