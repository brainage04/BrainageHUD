package io.github.brainage04.brainagehud.config.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;
import io.github.brainage04.brainagehud.util.JsonFiles;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;
import me.shedaniel.autoconfig.util.Utils;

/**
 * Reads a hand-edited or older config file by keeping every setting that still matches the shape of
 * its default and falling back for the setting alone when it does not. Cloth's Gson serializer
 * rejects the whole file for one wrong type, and writes in place, so an interrupted save can leave
 * it empty. Writes here go through a temporary file and a strict UTF-8 reader keeps malformed bytes
 * from being replaced and written back.
 */
public final class ModConfigSerializer implements ConfigSerializer<ModConfig> {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path path;
    private boolean unreadable;

    ModConfigSerializer(final Path path) {
        this.path = path;
    }

    public static ConfigSerializer.Factory<ModConfig> factory() {
        return (definition, configClass) -> new ModConfigSerializer(configPath(definition));
    }

    private static Path configPath(final Config definition) {
        return Utils.getConfigFolder().resolve(definition.name() + ".json");
    }

    @Override
    public void serialize(final ModConfig config) throws SerializationException {
        try {
            if (this.unreadable && !Files.notExists(this.path)) {
                JsonFiles.preserve(this.path);
            }
            this.unreadable = false;
            JsonFiles.write(this.path, GSON, config);
        } catch (IOException exception) {
            throw new SerializationException(exception);
        }
    }

    @Override
    public ModConfig deserialize() throws SerializationException {
        this.unreadable = false;
        if (Files.notExists(this.path)) {
            return this.createDefault();
        }
        try (Reader reader = Files.newBufferedReader(this.path)) {
            final JsonElement root = JsonParser.parseReader(reader);
            if (root.isJsonNull()) {
                // RepairingSerializer logs an empty file and supplies the defaults.
                return null;
            }
            if (!root.isJsonObject()) {
                throw new JsonSyntaxException("Expected a JSON object in " + this.path);
            }
            final JsonObject defaults = GSON.toJsonTree(this.createDefault()).getAsJsonObject();
            return GSON.fromJson(repair(root, defaults), ModConfig.class);
        } catch (IOException | RuntimeException exception) {
            this.unreadable = true;
            throw new SerializationException(exception);
        }
    }

    @Override
    public ModConfig createDefault() {
        return new ModConfig();
    }

    /** Keeps unknown members for maps while replacing a known member of the wrong type. */
    private static JsonElement repair(final JsonElement saved, final JsonElement defaults) {
        if (saved == null || saved.isJsonNull()) {
            return defaults == null ? JsonNull.INSTANCE : defaults;
        }
        if (defaults == null || defaults.isJsonNull()) {
            return saved;
        }
        if (saved.isJsonObject() && defaults.isJsonObject()) {
            final JsonObject result = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : saved.getAsJsonObject().entrySet()) {
                final JsonElement memberDefault = defaults.getAsJsonObject().get(entry.getKey());
                if (memberDefault == null) {
                    result.add(entry.getKey(), entry.getValue());
                } else {
                    result.add(entry.getKey(), repair(entry.getValue(), memberDefault));
                }
            }
            return result;
        }
        if (saved.isJsonArray() && defaults.isJsonArray()) {
            final JsonArray result = new JsonArray();
            final JsonArray defaultArray = defaults.getAsJsonArray();
            if (defaultArray.isEmpty()) {
                result.addAll(saved.getAsJsonArray());
                return result;
            }
            final JsonElement sample = defaultArray.get(0);
            for (JsonElement item : saved.getAsJsonArray()) {
                if (item.isJsonNull()) {
                    result.add(JsonNull.INSTANCE);
                } else if (sameShape(item, sample)) {
                    result.add(repair(item, sample));
                }
            }
            return result;
        }
        if (saved.isJsonPrimitive() && defaults.isJsonPrimitive()) {
            return compatible(saved.getAsJsonPrimitive(), defaults.getAsJsonPrimitive())
                    ? saved
                    : defaults;
        }
        return defaults;
    }

    private static boolean sameShape(final JsonElement saved, final JsonElement expected) {
        if (saved.isJsonObject() && expected.isJsonObject()) {
            return true;
        }
        if (saved.isJsonArray() && expected.isJsonArray()) {
            return true;
        }
        if (!saved.isJsonPrimitive() || !expected.isJsonPrimitive()) {
            return false;
        }
        return compatible(saved.getAsJsonPrimitive(), expected.getAsJsonPrimitive());
    }

    private static boolean compatible(final JsonPrimitive saved, final JsonPrimitive expected) {
        if (saved.isNumber() != expected.isNumber() || saved.isString() != expected.isString()) {
            return false;
        }
        if (!saved.isNumber()) {
            return true;
        }
        final Number base = expected.getAsNumber();
        if (base instanceof Float || base instanceof Double) {
            return true;
        }
        // Every integral setting in the config is an int; Gson refuses a fractional or
        // out-of-range number only after the whole config has already been rejected.
        try {
            new BigDecimal(saved.getAsString()).intValueExact();
            return true;
        } catch (NumberFormatException | ArithmeticException invalid) {
            return false;
        }
    }
}
