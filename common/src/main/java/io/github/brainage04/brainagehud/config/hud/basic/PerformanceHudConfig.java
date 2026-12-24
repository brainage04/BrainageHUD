package io.github.brainage04.brainagehud.config.hud.basic;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class PerformanceHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings =
            new CoreSettings(
                            ConfigDefaults.PERFORMANCE_HUD,
                            true,
                            ConfigDefaults.LEFT_STACK_X,
                            ConfigDefaults.STACK_Y,
                            EnumElementAnchor.TOP_LEFT,
                            EnumNumberSpacingOverride.SPACES)
                    .linkedTo(ConfigDefaults.POSITION_HUD, EnumLinkSide.BELOW);

    public boolean showFps = true;
    public boolean showRamUsage = false;
    public boolean showCpuUsage = false;
    @ConfigEntry.Gui.Tooltip public boolean showGpuUsage = false;
    @ConfigEntry.Gui.Tooltip public boolean showGpuFrameTime = false;

    public PerformanceHudConfig() {
        this.coreSettings
                .elementOverrides
                .lines
                .with("fps")
                .with("ram")
                .with("gpu")
                .with("gpuTime")
                .with("cpu");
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
