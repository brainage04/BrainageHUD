package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class FishingHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.FISHING_HUD,
                            true,
                            ConfigDefaults.REACH_HUD_DEFAULT_X,
                            ConfigDefaults.REACH_HUD_DEFAULT_Y,
                            EnumElementAnchor.CENTER)
                    .linkedTo(ConfigDefaults.REACH_HUD, EnumLinkSide.BELOW);

    public FishingHudConfig() {
        this.coreSettings.elementOverrides.lines.with("water").with("treasure").with("chances");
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
