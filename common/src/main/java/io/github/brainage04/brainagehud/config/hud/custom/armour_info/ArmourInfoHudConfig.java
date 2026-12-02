package io.github.brainage04.brainagehud.config.hud.custom.armour_info;

import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ArmourInfoHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = -150;
    private static final int DEFAULT_Y = -5;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Armour Info HUD", true, DEFAULT_X, DEFAULT_Y, ElementAnchor.BOTTOM_RIGHT);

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
