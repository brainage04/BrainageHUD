package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class StatusEffectHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.STATUS_EFFECT_HUD,
                            true,
                            ConfigDefaults.LEFT_STACK_X,
                            ConfigDefaults.STACK_Y,
                            EnumElementAnchor.TOP_LEFT)
                    .linkedTo(ConfigDefaults.NETWORK_HUD, EnumLinkSide.BELOW);

    @ConfigEntry.Gui.Tooltip public boolean showDurations = true;
    @ConfigEntry.Gui.Tooltip public boolean showIcons = true;
    @ConfigEntry.Gui.Tooltip public boolean hideVanillaStatusEffects = true;

    public StatusEffectHudConfig() {
        this.coreSettings.elementOverrides.lines.with("effects");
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
