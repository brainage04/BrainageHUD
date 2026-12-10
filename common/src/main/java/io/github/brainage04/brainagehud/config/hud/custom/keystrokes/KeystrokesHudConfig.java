package io.github.brainage04.brainagehud.config.hud.custom.keystrokes;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.IntegerOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class KeystrokesHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject public CoreSettings coreSettings = defaultCoreSettings();

    private static CoreSettings defaultCoreSettings() {
        final CoreSettings settings =
                new CoreSettings(
                        "Keystrokes HUD",
                        true,
                        ConfigDefaults.KEYSTROKES_HUD_DEFAULT_X,
                        ConfigDefaults.KEYSTROKES_HUD_DEFAULT_Y,
                        EnumElementAnchor.TOP_RIGHT);
        settings.elementOverrides.padding =
                new IntegerOverride(true, ConfigDefaults.KEYSTROKES_HUD_DEFAULT_KEY_PADDING);
        return settings;
    }

    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.KEYSTROKES_HUD_MIN_KEY_BACKDROP_OPACITY,
            max = ConfigDefaults.KEYSTROKES_HUD_MAX_KEY_BACKDROP_OPACITY)
    public int keyBackdropOpacity = ConfigDefaults.KEYSTROKES_HUD_DEFAULT_KEY_BACKDROP_OPACITY;

    public boolean showWasd = true;
    public boolean showSpace = true;
    public boolean showMouseButtons = true;
    public EnumClicksPerSecondFormat clicksPerSecondFormat = EnumClicksPerSecondFormat.LEFT_CLICK;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
