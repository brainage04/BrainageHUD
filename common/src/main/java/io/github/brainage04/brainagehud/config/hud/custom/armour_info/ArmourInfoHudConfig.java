package io.github.brainage04.brainagehud.config.hud.custom.armour_info;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ArmourInfoHudConfig implements ICoreSettingsContainer {
    /** The numbers above the icons, in the line settings. */
    public static final String NUMBERS = "numbers";

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Armour Info HUD",
                    true,
                    ConfigDefaults.ARMOUR_INFO_HUD_DEFAULT_X,
                    ConfigDefaults.ARMOUR_INFO_HUD_DEFAULT_Y,
                    EnumElementAnchor.BOTTOM,
                    EnumNumberSpacingOverride.SPACES);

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

    public ArmourInfoHudConfig() {
        this.coreSettings.elementOverrides.lines.withSize(
                NUMBERS, ConfigDefaults.ARMOUR_INFO_HUD_DEFAULT_NUMBER_SIZE);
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
