package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class FoodHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.FOOD_HUD,
                            true,
                            ConfigDefaults.RIGHT_STACK_X,
                            ConfigDefaults.BOTTOM_STACK_Y,
                            EnumElementAnchor.BOTTOM_RIGHT,
                            EnumNumberSpacingOverride.SPACES)
                    .linkedTo(ConfigDefaults.PROJECTILE_HUD, EnumLinkSide.ABOVE);

    @ConfigEntry.Gui.Tooltip public boolean showSlotCounts = false;

    public FoodHudConfig() {
        this.coreSettings.elementOverrides.lines.with("counts");
    }

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
