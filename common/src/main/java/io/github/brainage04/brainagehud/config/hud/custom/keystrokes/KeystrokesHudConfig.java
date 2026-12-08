package io.github.brainage04.brainagehud.config.hud.custom.keystrokes;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.IntegerOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class KeystrokesHudConfig implements ICoreSettingsContainer {
    /**
     * The gap between keys: this element's own padding override, on by default. With the 21-pixel
     * keys it makes the space bar and the clicks row 69 wide and both mouse buttons 33 wide, so
     * every label is centred exactly. The global padding is 2, which leaves LMB one pixel off-centre.
     */
    public static final int DEFAULT_KEY_PADDING = 3;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings = defaultCoreSettings();

    private static CoreSettings defaultCoreSettings() {
        CoreSettings settings =
                new CoreSettings("Keystrokes HUD", true, -5, 5, ElementAnchor.TOP_RIGHT);
        settings.elementOverrides.padding = new IntegerOverride(true, DEFAULT_KEY_PADDING);
        return settings;
    }

    @ConfigEntry.BoundedDiscrete(min = 0, max = 255)
    public int keyBackdropOpacity = 100;

    public boolean showWasd = true;
    public boolean showSpace = true;
    public boolean showMouseButtons = true;
    public ClicksPerSecondFormat clicksPerSecondFormat = ClicksPerSecondFormat.LEFT_CLICK;

    @Override
    public CoreSettings getCoreSettings() {
        return coreSettings;
    }

    @Override
    public void setCoreSettings(CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
