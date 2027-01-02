package io.github.brainage04.brainagehud.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class LegacyOptionParityTest {
    private static final Gson JSON = new Gson();

    private static JsonObject legacyOptions() throws IOException {
        final String path = "/assets/brainagehud/defaults/legacy.json";
        try (var reader =
                new InputStreamReader(
                        Objects.requireNonNull(
                                LegacyOptionParityTest.class.getResourceAsStream(path), path),
                        StandardCharsets.UTF_8)) {
            return JSON.fromJson(reader, JsonObject.class);
        }
    }

    @Test
    void legacyOptionDefaultsFollowTheModernConfigFactory() throws IOException {
        final ModConfig config = new ModConfig();
        final JsonObject legacy = legacyOptions();

        assertEquals(config.qualityOfLifeConfig.fullbright, legacy.get("fullbright").getAsFloat());
        assertEquals(config.waypointConfig.showInWorld, legacy.get("showInWorld").getAsBoolean());
        assertEquals(
                config.waypointConfig.showWorldCentre,
                legacy.get("showWorldCentre").getAsBoolean());
        assertEquals(
                config.waypointConfig.worldCentreColour,
                legacy.get("worldCentreColour").getAsInt());
        assertEquals(config.waypointConfig.showBeams, legacy.get("showBeams").getAsBoolean());
        assertEquals(config.waypointConfig.showMarkers, legacy.get("showMarkers").getAsBoolean());
        assertEquals(config.waypointConfig.showLabels, legacy.get("showLabels").getAsBoolean());
        assertEquals(
                config.waypointConfig.alwaysShowNames,
                legacy.get("alwaysShowNames").getAsBoolean());
        assertEquals(
                config.waypointConfig.labelScalePercent,
                legacy.get("labelScalePercent").getAsInt());
        assertEquals(
                config.enchantInfoConfig.highlightMaxLevelEnchants,
                legacy.get("highlightMaxLevelEnchants").getAsBoolean());
        assertEquals(
                String.join(", ", config.enchantInfoConfig.blacklistedEnchantmentIds),
                legacy.get("blacklistedEnchantmentIds").getAsString());
    }
}
