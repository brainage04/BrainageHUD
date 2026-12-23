package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class FoodHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Food HUD",
                    true,
                    ConfigDefaults.FOOD_HUD_DEFAULT_X,
                    ConfigDefaults.FOOD_HUD_DEFAULT_Y,
                    EnumElementAnchor.TOP_RIGHT,
                    EnumNumberSpacingOverride.SPACES);

    @ConfigEntry.Gui.Tooltip public boolean showSlotCounts = false;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
