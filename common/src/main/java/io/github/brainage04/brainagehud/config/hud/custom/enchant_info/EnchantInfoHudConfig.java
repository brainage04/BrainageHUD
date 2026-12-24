package io.github.brainage04.brainagehud.config.hud.custom.enchant_info;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.IntegerOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class EnchantInfoHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.ENCHANT_INFO_HUD,
                            true,
                            ConfigDefaults.LEFT_STACK_X,
                            ConfigDefaults.STACK_Y,
                            EnumElementAnchor.TOP_LEFT)
                    .linkedTo(ConfigDefaults.POSITION_HUD, EnumLinkSide.RIGHT);

    public boolean showItemName = true;
    @ConfigEntry.Gui.Tooltip public boolean compactMode = true;
    @ConfigEntry.Gui.Tooltip public boolean showEnchantments = true;
    @ConfigEntry.Gui.Tooltip public boolean showMaxLevels = true;
    @ConfigEntry.Gui.Tooltip public boolean showMissingEnchantments = true;
    @ConfigEntry.Gui.Tooltip public boolean showMissingHeader = true;

    public EnchantInfoHudConfig() {
        this.coreSettings.elementOverrides.maxWidth =
                new IntegerOverride(true, ConfigDefaults.ENCHANT_INFO_HUD_DEFAULT_MAX_WIDTH);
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
