package io.github.brainage04.brainagehud.legacy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Keep modern renderer/element keys intact, including settings not available in older clients. */
final class Settings {
    private static final Logger LOG = Logger.getLogger("BrainageHUD");
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Set<Path> unreadable = new HashSet<>();
    private final boolean readOnly;
    final Path directory, oldDirectory;
    final JsonObject renderer = defaults("renderer");
    final JsonObject elements = defaults("elements");
    final JsonObject options = defaults("legacy");

    Settings(File configDir) {
        directory = configDir.toPath().resolve("brainagehud");
        oldDirectory = configDir.toPath().resolve("togglesprint");
        readOnly = aliasesOriginal();
        if (readOnly) LOG.warning("BrainageHUD and ToggleSprint share a config directory. No settings will be written.");
        Path existing = directory.resolve("config.json");
        Path old = Files.exists(existing) ? existing : oldDirectory.resolve("config.json");
        if (Files.exists(old) && !Files.exists(file("legacy"))) {
            JsonObject previous = read(old);
            if (previous != null) {
                JsonObject oldRenderer = GSON.toJsonTree(renderer).getAsJsonObject();
                JsonObject oldElements = GSON.toJsonTree(elements).getAsJsonObject();
                JsonObject oldOptions = GSON.toJsonTree(options).getAsJsonObject();
                try {
                    Migration.importSettings(previous, this);
                } catch (RuntimeException invalid) {
                    replace(renderer, oldRenderer);
                    replace(elements, oldElements);
                    replace(options, oldOptions);
                    LOG.log(Level.WARNING, "Could not import " + old, invalid);
                }
            }
        }
        load("renderer", renderer);
        load("elements", elements);
        load("legacy", options);
    }

    private static void replace(JsonObject target, JsonObject source) {
        ArrayList<String> keys = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : target.entrySet()) keys.add(entry.getKey());
        for (String key : keys) target.remove(key);
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            target.add(entry.getKey(), entry.getValue());
        }
    }

    private boolean aliasesOriginal() {
        try {
            return Files.exists(directory) && Files.exists(oldDirectory) && Files.isSameFile(directory, oldDirectory);
        } catch (IOException error) {
            LOG.log(Level.WARNING, "Unable to distinguish the two config directories", error);
            return true;
        }
    }

    private void load(String name, JsonObject target) {
        Path path = file(name);
        if (!Files.exists(path)) {
            write(name, target);
            return;
        }
        JsonObject saved = read(path);
        if (saved != null) merge(target, saved);
    }

    // A missing/invalid field inherits just its own default; preserve unknown keys on round trips.
    private static void merge(JsonObject target, JsonObject saved) {
        for (Map.Entry<String, JsonElement> e : saved.entrySet()) {
            String key = e.getKey();
            JsonElement value = e.getValue();
            JsonElement base = target.get(key);
            if (base == null) {
                if (!value.isJsonNull()) target.add(key, value);
            } else if (base.isJsonObject() && value.isJsonObject()) {
                merge(base.getAsJsonObject(), value.getAsJsonObject());
            } else if (base.isJsonPrimitive() && value.isJsonPrimitive()) {
                JsonPrimitive a = base.getAsJsonPrimitive(), b = value.getAsJsonPrimitive();
                if (a.isNumber() == b.isNumber() && a.isString() == b.isString()) target.add(key, value);
            }
        }
    }

    static JsonObject defaults(String name) {
        String path = "/assets/brainagehud/defaults/" + name + ".json";
        InputStream stream = Settings.class.getResourceAsStream(path);
        if (stream == null) throw new IllegalStateException("Missing defaults: " + path);
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader).getAsJsonObject();
        } catch (IOException error) {
            throw new IllegalStateException(path, error);
        }
    }

    Path file(String name) {
        return directory.resolve(name + ".json");
    }

    JsonObject read(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement root = new JsonParser().parse(reader);
            if (!root.isJsonObject()) throw new JsonParseException("Expected an object");
            return root.getAsJsonObject();
        } catch (IOException | JsonParseException error) {
            protect(path, error);
            return null;
        }
    }

    void protect(Path path, Exception error) {
        unreadable.add(path);
        LOG.log(Level.WARNING, "Cannot read " + path + "; leaving it untouched", error);
    }

    /** The renderer holds references to sub-objects, so undo must restore in place. */
    Runnable snapshot() {
        JsonObject oldRenderer = GSON.toJsonTree(renderer).getAsJsonObject();
        JsonObject oldElements = GSON.toJsonTree(elements).getAsJsonObject();
        JsonObject oldOptions = GSON.toJsonTree(options).getAsJsonObject();
        return () -> {
            merge(renderer, oldRenderer);
            merge(elements, oldElements);
            merge(options, oldOptions);
        };
    }

    boolean save() {
        return write("renderer", renderer) & write("elements", elements) & write("legacy", options);
    }

    boolean write(String name, Object data) {
        Path target = file(name);
        if (readOnly || unreadable.contains(target)) return false;
        try {
            Files.createDirectories(directory);
            Path temp = Files.createTempFile(directory, name, ".tmp");
            try {
                try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                    GSON.toJson(data, writer);
                }
                try {
                    Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException error) {
            LOG.log(Level.WARNING, "Cannot save " + target, error);
            return false;
        }
    }

    JsonObject panel(String id) {
        return elements.getAsJsonObject(id + "HudConfig");
    }

    boolean on(String key) {
        return options.get(key).getAsBoolean();
    }

    int margin() {
        return HudLayout.clamp(renderer.get("screenMargin").getAsInt(), 0, 50);
    }
}
