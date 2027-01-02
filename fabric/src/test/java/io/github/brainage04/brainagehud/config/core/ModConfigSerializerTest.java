package io.github.brainage04.brainagehud.config.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import me.shedaniel.autoconfig.serializer.ConfigSerializer.SerializationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModConfigSerializerTest {
    @TempDir Path directory;

    private Path file() {
        return this.directory.resolve("brainagehud.json");
    }

    @Test
    void validSettingsRoundTripAndLeaveNoTemporaryFile()
            throws IOException, SerializationException {
        final ModConfigSerializer serializer = new ModConfigSerializer(this.file());
        final ModConfig config = new ModConfig();
        config.networkHudConfig.updatePingTickInterval = 7;
        config.enchantInfoConfig.blacklistedEnchantmentIds =
                List.of("minecraft:fortune", "minecraft:smite");

        serializer.serialize(config);
        final ModConfig loaded = serializer.deserialize();

        assertEquals(7, loaded.networkHudConfig.updatePingTickInterval);
        assertEquals(
                List.of("minecraft:fortune", "minecraft:smite"),
                loaded.enchantInfoConfig.blacklistedEnchantmentIds);
        try (var entries = Files.list(this.directory)) {
            assertEquals(List.of(this.file()), entries.toList());
        }
    }

    @Test
    void aWrongFieldDefaultsAloneWhileValidAndUnknownEntriesSurvive()
            throws IOException, SerializationException {
        Files.writeString(
                this.file(),
                "{\n"
                        + "\"networkHudConfig\":{\"updatePingTickInterval\":7,"
                        + "\"tpsDecimalPlaces\":\"bad\"},\n"
                        + "\"qualityOfLifeConfig\":{\"fullbright\":\"bad\"},\n"
                        + "\"enchantInfoConfig\":null,\n"
                        + "\"positionHudConfig\":{\"showPosition\":false,"
                        + "\"coreSettings\":{\"elementOverrides\":{\"lines\":{\"lines\":{"
                        + "\"custom\":{\"showName\":false,\"gap\":2,\"size\":80}}}}}}\n"
                        + "}");
        final ModConfigSerializer serializer = new ModConfigSerializer(this.file());

        final ModConfig loaded = serializer.deserialize();

        assertEquals(7, loaded.networkHudConfig.updatePingTickInterval);
        assertEquals(1, loaded.networkHudConfig.tpsDecimalPlaces);
        assertEquals(0.0F, loaded.qualityOfLifeConfig.fullbright);
        assertEquals(
                new ModConfig().enchantInfoConfig.blacklistedEnchantmentIds,
                loaded.enchantInfoConfig.blacklistedEnchantmentIds);
        assertFalse(loaded.positionHudConfig.showPosition);
        assertTrue(
                loaded.positionHudConfig
                        .coreSettings
                        .elementOverrides
                        .lines
                        .all()
                        .containsKey("custom"));
    }

    @Test
    void outOfRangeNumbersDefaultWithoutLosingOtherSettings()
            throws IOException, SerializationException {
        Files.writeString(
                this.file(),
                "{\"networkHudConfig\":{\"updatePingTickInterval\":1e999,"
                        + "\"pingIntervalsTracked\":9}}");
        final ModConfigSerializer serializer = new ModConfigSerializer(this.file());

        final ModConfig loaded = serializer.deserialize();

        assertEquals(10, loaded.networkHudConfig.updatePingTickInterval);
        assertEquals(9, loaded.networkHudConfig.pingIntervalsTracked);
    }

    @Test
    void malformedOrMisencodedFilesAreLeftUntouched() throws IOException, SerializationException {
        final ModConfigSerializer serializer = new ModConfigSerializer(this.file());
        final byte[] malformed = "{broken:".getBytes(StandardCharsets.UTF_8);
        Files.write(this.file(), malformed);
        assertThrows(SerializationException.class, serializer::deserialize);
        assertArrayEquals(malformed, Files.readAllBytes(this.file()));

        serializer.serialize(new ModConfig());
        assertArrayEquals(
                malformed,
                Files.readAllBytes(this.directory.resolve("brainagehud.json.unreadable")));

        final ByteArrayOutputStream invalid = new ByteArrayOutputStream();
        invalid.write(
                "{\"qualityOfLifeConfig\":{\"fullbright\":0.5},\"extra\":\"x"
                        .getBytes(StandardCharsets.UTF_8));
        invalid.write(0xff);
        invalid.write("\"}".getBytes(StandardCharsets.UTF_8));
        final byte[] bytes = invalid.toByteArray();
        Files.write(this.file(), bytes);
        assertThrows(SerializationException.class, serializer::deserialize);
        assertArrayEquals(bytes, Files.readAllBytes(this.file()));

        serializer.serialize(new ModConfig());
        assertArrayEquals(
                malformed,
                Files.readAllBytes(this.directory.resolve("brainagehud.json.unreadable")));
        assertArrayEquals(
                bytes, Files.readAllBytes(this.directory.resolve("brainagehud.json.unreadable.1")));
    }

    @Test
    void anEmptyFileAsksTheOuterSerializerForDefaults() throws IOException, SerializationException {
        Files.write(this.file(), new byte[0]);
        assertNull(new ModConfigSerializer(this.file()).deserialize());
    }
}
