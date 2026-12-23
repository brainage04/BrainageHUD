package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.custom.LineSettings;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class PositionHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Position HUD",
                    true,
                    ConfigDefaults.POSITION_HUD_DEFAULT_X,
                    ConfigDefaults.POSITION_HUD_DEFAULT_Y,
                    EnumElementAnchor.TOP_LEFT,
                    EnumNumberSpacingOverride.SPACES);

    public boolean showPosition = true;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int positionDecimalPlaces = 1;

    @ConfigEntry.Gui.Tooltip public boolean showChunkPosition = true;
    @ConfigEntry.Gui.Tooltip public boolean cCounter = true;
    @ConfigEntry.Gui.Tooltip public boolean eCounter = true;
    @ConfigEntry.Gui.Tooltip public boolean showDirection = true;
    public boolean showRotation = true;
    @ConfigEntry.Gui.Tooltip public boolean showTrueYaw = false;
    @ConfigEntry.Gui.Tooltip public boolean rotationOnlyWithFarmingTool = false;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int rotationDecimalPlaces = 2;

    @ConfigEntry.Gui.Tooltip public boolean showLight = true;
    @ConfigEntry.Gui.Tooltip public boolean showBiome = true;

    public PositionHudConfig() {
        this.coreSettings
                .elementOverrides
                .lines
                .with("position", true, 1)
                .with("sections")
                .with("facing", false, LineSettings.DEFAULT_GAP)
                .with("rotation", false, LineSettings.DEFAULT_GAP)
                .with("light", false, LineSettings.DEFAULT_GAP)
                .with("biome", false, LineSettings.DEFAULT_GAP);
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
