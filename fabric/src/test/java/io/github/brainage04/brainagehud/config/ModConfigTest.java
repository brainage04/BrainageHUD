package io.github.brainage04.brainagehud.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import org.junit.jupiter.api.Test;

class ModConfigTest {
    @Test
    void handEditedValuesCannotCreateZeroDivisorsOrInvalidRenderingRanges() {
        final ModConfig config = new ModConfig();
        config.performanceHudConfig.updatePingTickInterval = 0;
        config.performanceHudConfig.pingIntervalsTracked = -5;
        config.performanceHudConfig.tpsIntervalsTracked = -1;
        config.positionHudConfig.positionDecimalPlaces = -1;
        config.waypointConfig.labelScalePercent = -100;
        config.itemLogHudConfig.scalePercent = 0;
        config.itemLogHudConfig.fadeSeconds = 0;
        config.itemLogHudConfig.maxEntries = 0;
        config.keystrokesHudConfig.keyBackdropOpacity = -1;
        config.qualityOfLifeConfig.fullbright = -5;

        config.validatePostLoad();

        assertEquals(1, config.performanceHudConfig.updatePingTickInterval);
        assertEquals(1, config.performanceHudConfig.pingIntervalsTracked);
        assertEquals(1, config.performanceHudConfig.tpsIntervalsTracked);
        assertEquals(0, config.positionHudConfig.positionDecimalPlaces);
        assertEquals(50, config.waypointConfig.labelScalePercent);
        assertEquals(
                ConfigDefaults.ITEM_LOG_HUD_MIN_SCALE_PERCENT,
                config.itemLogHudConfig.scalePercent);
        assertEquals(
                ConfigDefaults.ITEM_LOG_HUD_MIN_FADE_SECONDS, config.itemLogHudConfig.fadeSeconds);
        assertEquals(
                ConfigDefaults.ITEM_LOG_HUD_MIN_MAX_ENTRIES, config.itemLogHudConfig.maxEntries);
        assertEquals(0, config.keystrokesHudConfig.keyBackdropOpacity);
        assertEquals(-1, config.qualityOfLifeConfig.fullbright);
    }

    @Test
    void itemLogHudSettingsAboveMaximumAreClamped() {
        final ModConfig config = new ModConfig();
        config.itemLogHudConfig.scalePercent = 500;
        config.itemLogHudConfig.fadeSeconds = 120;
        config.itemLogHudConfig.maxEntries = 99;

        config.validatePostLoad();

        assertEquals(
                ConfigDefaults.ITEM_LOG_HUD_MAX_SCALE_PERCENT,
                config.itemLogHudConfig.scalePercent);
        assertEquals(
                ConfigDefaults.ITEM_LOG_HUD_MAX_FADE_SECONDS, config.itemLogHudConfig.fadeSeconds);
        assertEquals(
                ConfigDefaults.ITEM_LOG_HUD_MAX_MAX_ENTRIES, config.itemLogHudConfig.maxEntries);
    }

    @Test
    void validCustomSettingsSurvivePostLoadValidation() {
        final ModConfig config = new ModConfig();
        config.performanceHudConfig.updatePingTickInterval = 7;
        config.performanceHudConfig.tpsIntervalsTracked = 9;
        config.motionHudConfig.decimalPlaces = 3;
        config.waypointConfig.labelScalePercent = 175;
        config.itemLogHudConfig.scalePercent = 150;
        config.itemLogHudConfig.fadeSeconds = 12;
        config.itemLogHudConfig.maxEntries = 10;
        config.qualityOfLifeConfig.fullbright = 0.5F;

        config.validatePostLoad();

        assertEquals(7, config.performanceHudConfig.updatePingTickInterval);
        assertEquals(9, config.performanceHudConfig.tpsIntervalsTracked);
        assertEquals(3, config.motionHudConfig.decimalPlaces);
        assertEquals(175, config.waypointConfig.labelScalePercent);
        assertEquals(150, config.itemLogHudConfig.scalePercent);
        assertEquals(12, config.itemLogHudConfig.fadeSeconds);
        assertEquals(10, config.itemLogHudConfig.maxEntries);
        assertEquals(0.5F, config.qualityOfLifeConfig.fullbright);
    }
}
