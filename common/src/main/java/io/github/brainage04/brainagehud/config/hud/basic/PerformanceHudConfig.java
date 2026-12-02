package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class PerformanceHudConfig implements ICoreSettingsContainer {
    private static final int DEFAULT_X = 5;
    private static final int DEFAULT_Y = 99;

    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings("Performance HUD", true, DEFAULT_X, DEFAULT_Y, ElementAnchor.TOP_LEFT);

    public boolean showFps = true;
    public boolean showRamUsage = false;
    public boolean showCpuUsage = false;
    @ConfigEntry.Gui.Tooltip public boolean showGpuUsage = false;
    @ConfigEntry.Gui.Tooltip public boolean showGpuFrameTime = false;

    @Override
    public CoreSettings getCoreSettings() {
        return this.coreSettings;
    }

    @Override
    public void setCoreSettings(final CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
