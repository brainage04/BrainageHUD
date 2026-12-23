package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ProjectileHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Projectile HUD",
                    true,
                    ConfigDefaults.LIST_STACK_DEFAULT_X,
                    ConfigDefaults.LIST_STACK_DEFAULT_Y,
                    EnumElementAnchor.BOTTOM_RIGHT,
                    EnumNumberSpacingOverride.SPACES,
                    EnumTextAlignmentOverride.EDGES);

    public boolean showArrows = true;
    public boolean showSnowballs = true;
    public boolean showEggs = true;
    public boolean showEnderPearls = true;
    public boolean showWindCharges = true;
    @ConfigEntry.Gui.Tooltip public boolean showSlotCounts = false;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
