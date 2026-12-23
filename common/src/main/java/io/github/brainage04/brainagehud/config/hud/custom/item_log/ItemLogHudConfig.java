package io.github.brainage04.brainagehud.config.hud.custom.item_log;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class ItemLogHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                    "Item Log HUD",
                    true,
                    ConfigDefaults.ITEM_LOG_HUD_DEFAULT_X,
                    ConfigDefaults.ITEM_LOG_HUD_DEFAULT_Y,
                    EnumElementAnchor.TOP_RIGHT,
                    EnumNumberSpacingOverride.GLOBAL,
                    EnumTextAlignmentOverride.EDGES);

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.ITEM_LOG_HUD_MIN_SCALE_PERCENT,
            max = ConfigDefaults.ITEM_LOG_HUD_MAX_SCALE_PERCENT)
    public int scalePercent = ConfigDefaults.ITEM_LOG_HUD_DEFAULT_SCALE_PERCENT;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.ITEM_LOG_HUD_MIN_FADE_SECONDS,
            max = ConfigDefaults.ITEM_LOG_HUD_MAX_FADE_SECONDS)
    public int fadeSeconds = ConfigDefaults.ITEM_LOG_HUD_DEFAULT_FADE_SECONDS;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.ITEM_LOG_HUD_MIN_MAX_ENTRIES,
            max = ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES)
    public int maxEntries = ConfigDefaults.ITEM_LOG_HUD_DEFAULT_MAX_ENTRIES;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
