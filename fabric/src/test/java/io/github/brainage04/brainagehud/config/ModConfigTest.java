package io.github.brainage04.brainagehud.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.other.EnchantInfoConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModConfigTest {
    @Test
    void handEditedValuesCannotCreateZeroDivisorsOrInvalidRenderingRanges() {
        final ModConfig config = new ModConfig();
        config.networkHudConfig.updatePingTickInterval = 0;
        config.networkHudConfig.pingIntervalsTracked = -5;
        config.networkHudConfig.tpsIntervalsTracked = -1;
        config.positionHudConfig.positionDecimalPlaces = -1;
        config.waypointConfig.labelScalePercent = -100;
        config.itemLogHudConfig.scalePercent = 0;
        config.itemLogHudConfig.fadeSeconds = 0;
        config.itemLogHudConfig.maxEntries = 0;
        config.keystrokesHudConfig.keyBackdropOpacity = -1;
        config.qualityOfLifeConfig.fullbright = -5;

        config.validatePostLoad();

        assertEquals(1, config.networkHudConfig.updatePingTickInterval);
        assertEquals(1, config.networkHudConfig.pingIntervalsTracked);
        assertEquals(1, config.networkHudConfig.tpsIntervalsTracked);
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
        config.networkHudConfig.updatePingTickInterval = 7;
        config.networkHudConfig.tpsIntervalsTracked = 9;
        config.motionHudConfig.decimalPlaces = 3;
        config.waypointConfig.labelScalePercent = 175;
        config.itemLogHudConfig.scalePercent = 150;
        config.itemLogHudConfig.fadeSeconds = 12;
        config.itemLogHudConfig.maxEntries = 10;
        config.qualityOfLifeConfig.fullbright = 0.5F;

        config.validatePostLoad();

        assertEquals(7, config.networkHudConfig.updatePingTickInterval);
        assertEquals(9, config.networkHudConfig.tpsIntervalsTracked);
        assertEquals(3, config.motionHudConfig.decimalPlaces);
        assertEquals(175, config.waypointConfig.labelScalePercent);
        assertEquals(150, config.itemLogHudConfig.scalePercent);
        assertEquals(12, config.itemLogHudConfig.fadeSeconds);
        assertEquals(10, config.itemLogHudConfig.maxEntries);
        assertEquals(0.5F, config.qualityOfLifeConfig.fullbright);
    }

    @Test
    void nullBlacklistEntriesAndNullBlacklistAreRepaired() {
        final ModConfig config = new ModConfig();
        config.enchantInfoConfig.blacklistedEnchantmentIds =
                new ArrayList<>(Arrays.asList("minecraft:fortune", null, "minecraft:smite"));

        config.validatePostLoad();

        assertEquals(
                List.of("minecraft:fortune", "minecraft:smite"),
                config.enchantInfoConfig.blacklistedEnchantmentIds);

        config.enchantInfoConfig.blacklistedEnchantmentIds = null;
        config.validatePostLoad();

        assertEquals(
                new EnchantInfoConfig().blacklistedEnchantmentIds,
                config.enchantInfoConfig.blacklistedEnchantmentIds);
    }
}
