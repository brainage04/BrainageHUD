package io.github.brainage04.brainagehud.config.hud.custom.keystrokes;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class KeystrokesHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = -5;
    private static final int DEFAULT_Y = 5;
    public static final int MIN_KEY_BACKDROP_OPACITY = 0;
    public static final int MAX_KEY_BACKDROP_OPACITY = 255;
    public static final int DEFAULT_KEY_BACKDROP_OPACITY = 100;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings("Keystrokes HUD", true, DEFAULT_X, DEFAULT_Y, ElementAnchor.TOP_RIGHT);

    @ConfigEntry.BoundedDiscrete(min = MIN_KEY_BACKDROP_OPACITY, max = MAX_KEY_BACKDROP_OPACITY)
    public int keyBackdropOpacity = DEFAULT_KEY_BACKDROP_OPACITY;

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
