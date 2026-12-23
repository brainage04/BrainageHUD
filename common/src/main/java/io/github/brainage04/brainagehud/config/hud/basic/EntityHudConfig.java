package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class EntityHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Entity HUD",
                    false,
                    ConfigDefaults.LIST_STACK_DEFAULT_X,
                    ConfigDefaults.LIST_STACK_DEFAULT_Y,
                    EnumElementAnchor.BOTTOM_RIGHT,
                    EnumNumberSpacingOverride.SPACES,
                    EnumTextAlignmentOverride.EDGES);

    @ConfigEntry.Gui.Tooltip public boolean showCreatures = true;
    @ConfigEntry.Gui.Tooltip public boolean showWaterCreatures = true;
    @ConfigEntry.Gui.Tooltip public boolean showAmbient = true;
    @ConfigEntry.Gui.Tooltip public boolean showMonsters = true;
    @ConfigEntry.Gui.Tooltip public boolean showOthers = true;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
