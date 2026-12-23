package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class StatusEffectHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Status Effect HUD",
                    true,
                    ConfigDefaults.STATUS_EFFECT_HUD_DEFAULT_X,
                    ConfigDefaults.STATUS_EFFECT_HUD_DEFAULT_Y,
                    EnumElementAnchor.TOP_LEFT);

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
