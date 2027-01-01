package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.shared.HudNumbers;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class MotionHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.MOTION_HUD,
                            false,
                            ConfigDefaults.RIGHT_STACK_X,
                            ConfigDefaults.BOTTOM_STACK_Y,
                            EnumElementAnchor.BOTTOM_RIGHT,
                            EnumNumberSpacingOverride.SPACES)
                    .linkedTo(ConfigDefaults.ENTITY_HUD, EnumLinkSide.ABOVE);

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = HudNumbers.MAX_DECIMAL_PLACES)
    public int decimalPlaces = 2;

    public boolean showAxes = true;
    public boolean showHorizontalSpeed = true;
    @ConfigEntry.Gui.Tooltip public boolean showBlocksPerTick = false;

    public MotionHudConfig() {
        this.coreSettings.elementOverrides.lines.with("axes").with("speed");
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
