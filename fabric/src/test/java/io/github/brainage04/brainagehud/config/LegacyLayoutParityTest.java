package io.github.brainage04.brainagehud.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class LegacyLayoutParityTest {
    private static final Gson JSON = new Gson();

    private static JsonObject legacy(final String name) throws IOException {
        final String path = "/assets/brainagehud/defaults/" + name + ".json";
        try (var reader =
                new InputStreamReader(
                        Objects.requireNonNull(
                                LegacyLayoutParityTest.class.getResourceAsStream(path), path),
                        StandardCharsets.UTF_8)) {
            return JSON.fromJson(reader, JsonObject.class);
        }
    }

    private static JsonObject elements() {
        final JsonObject config = JSON.toJsonTree(new ModConfig()).getAsJsonObject();
        config.entrySet()
                .removeIf(
                        entry ->
                                !entry.getValue().isJsonObject()
                                        || !entry.getValue().getAsJsonObject().has("coreSettings"));
        return config;
    }

    /** Generate from factory defaults, never from a player's installation. */
    public static void main(final String[] args) throws IOException {
        final Path defaults = Files.createDirectories(Path.of(args[0]));
        final Gson writer = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        Files.writeString(defaults.resolve("elements.json"), writer.toJson(elements()) + "\n");
        Files.writeString(
                defaults.resolve("renderer.json"),
                writer.toJson(new HudRendererLibConfig()) + "\n");
    }

    @Test
    void legacyPanelsFollowModernSettingsIncludingAnchorsAndLinks() throws IOException {
        final JsonObject config = elements();
        final JsonObject panels = legacy("elements");
        assertEquals(config.keySet(), panels.keySet());
        for (final String name : config.keySet()) {
            assertEquals(config.get(name), panels.get(name), name);
        }
    }

    @Test
    void legacyTextStyleAndSpacingFollowTheRenderer() throws IOException {
        assertEquals(JSON.toJsonTree(new HudRendererLibConfig()), legacy("renderer"));
    }
}
