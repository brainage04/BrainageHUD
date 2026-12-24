package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal") // the config library writes the fields
public class SubtitlesHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.SUBTITLES_HUD,
                            true,
                            ConfigDefaults.RIGHT_STACK_X,
                            ConfigDefaults.BOTTOM_STACK_Y,
                            EnumElementAnchor.BOTTOM_RIGHT)
                    .linkedTo(ConfigDefaults.PROJECTILE_HUD, EnumLinkSide.LEFT);

    /** Whether the game's Show Subtitles was switched on once. After that it is the player's. */
    @ConfigEntry.Gui.Excluded public boolean hasSwitchedSubtitlesOn = false;

    public SubtitlesHudConfig() {
        this.coreSettings.elementOverrides.textAlignment = EnumTextAlignmentOverride.CENTER;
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
