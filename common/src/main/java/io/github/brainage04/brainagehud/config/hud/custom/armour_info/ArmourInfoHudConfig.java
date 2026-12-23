package io.github.brainage04.brainagehud.config.hud.custom.armour_info;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ArmourInfoHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Armour Info HUD",
                    true,
                    ConfigDefaults.ARMOUR_INFO_HUD_DEFAULT_X,
                    ConfigDefaults.ARMOUR_INFO_HUD_DEFAULT_Y,
                    EnumElementAnchor.BOTTOM,
                    EnumNumberSpacingOverride.GLOBAL,
                    EnumTextAlignmentOverride.EDGES);

    public boolean showArmour = true;
    public boolean showMainHand = false;
    public boolean showOffHand = false;
    public boolean showItemNames = false;
    @ConfigEntry.Gui.Tooltip public boolean showDurabilityBar = true;

    @ConfigEntry.Gui.Tooltip
    public EnumDurabilityFormat durabilityFormat = EnumDurabilityFormat.FIRST_NUMBER;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = MathUtils.MAX_DECIMAL_PLACES)
    public int durabilityDecimalPlaces = 1;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
