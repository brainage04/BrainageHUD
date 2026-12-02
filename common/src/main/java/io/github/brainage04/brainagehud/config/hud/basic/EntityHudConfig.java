package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class EntityHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = -5;
    private static final int DEFAULT_Y = 125;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings("Entity HUD", false, DEFAULT_X, DEFAULT_Y, ElementAnchor.TOP_RIGHT);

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
