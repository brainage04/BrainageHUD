package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;

public final class CrosshairSpace {
    /** From the bottom of the crosshair to that of the icon below it (26.3 Hud.java:447-461). */
    private static final int ATTACK_INDICATOR_HEIGHT = 18;

    private CrosshairSpace() {}

    /**
     * Elements at the default place below the crosshair start below the attack indicator when the
     * game may draw it there, and do not wait for it, so that they do not jump.
     */
    public static void keepClear() {
        final ModConfig config = ConfigUtils.getConfig();
        final boolean hasIndicator =
                Minecraft.getInstance().options.attackIndicator().get()
                        == AttackIndicatorStatus.CROSSHAIR;
        keepClear(config.reachHudConfig.coreSettings, hasIndicator);
        keepClear(config.fishingHudConfig.coreSettings, hasIndicator);
    }

    private static void keepClear(final CoreSettings settings, final boolean hasIndicator) {
        final boolean isAtDefault =
                settings.elementAnchor == EnumElementAnchor.CENTER
                        && settings.x == ConfigDefaults.REACH_HUD_DEFAULT_X
                        && settings.y == ConfigDefaults.REACH_HUD_DEFAULT_Y;
        settings.offsetY = hasIndicator && isAtDefault ? ATTACK_INDICATOR_HEIGHT : 0;
    }
}
