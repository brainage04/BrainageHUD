package io.github.brainage04.brainagehud.config.hud.custom.enchant_info;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class EnchantInfoHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = 150;
    private static final int DEFAULT_Y = 5;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Enchant Info HUD", true, DEFAULT_X, DEFAULT_Y, ElementAnchor.TOP_LEFT);

    public boolean showItemName = true;
    @ConfigEntry.Gui.Tooltip public boolean compactMode = true;
    @ConfigEntry.Gui.Tooltip public boolean showEnchantments = true;
    @ConfigEntry.Gui.Tooltip public boolean showMaxLevels = true;
    @ConfigEntry.Gui.Tooltip public boolean showMissingEnchantments = true;
    @ConfigEntry.Gui.Tooltip public boolean showMissingHeader = true;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
