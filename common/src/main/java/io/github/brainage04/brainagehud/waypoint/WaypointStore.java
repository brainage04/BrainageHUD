package io.github.brainage04.brainagehud.waypoint;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import io.github.brainage04.brainagehud.BrainageHUD;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.ref.WeakReference;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;

public final class WaypointStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type WORLDS_TYPE =
            new TypeToken<LinkedHashMap<String, ArrayList<Waypoint>>>() {}.getType();
    private static final int[] COLOURS = {
        0xFF5555, 0x55FF55, 0x5555FF, 0xFFFF55, 0xFF55FF, 0x55FFFF,
        0xFFAA00, 0xAA00AA, 0x00AAAA, 0xFFFFFF, 0xAAAAAA, 0x00AA00
    };

    private static Map<String, List<Waypoint>> worlds;

    private static WeakReference<IntegratedServer> lastServer = new WeakReference<>(null);
    private static Optional<String> lastServerKey = Optional.empty();

    private WaypointStore() {}

    public static Optional<List<Waypoint>> current() {
        return currentWorldKey()
                .map(key -> load().computeIfAbsent(key, ignored -> new ArrayList<>()));
    }

    public static Optional<String> currentWorldKey() {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return Optional.empty();
        }

        final IntegratedServer server = minecraft.getSingleplayerServer();
        if (server != null) {
            if (server != lastServer.get()) {
                final Path root =
                        server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
                lastServerKey = Optional.of("singleplayer/" + root.getFileName());
                lastServer = new WeakReference<>(server);
            }
            return lastServerKey;
        }

        final ServerData serverData = minecraft.getCurrentServer();
        if (serverData != null) {
            return Optional.of("server/" + serverData.ip.toLowerCase(Locale.ROOT));
        }

        return Optional.empty();
    }

    public static void save() {
        final Path file = file();
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(load(), writer);
            }
            Files.move(
                    temporary,
                    file,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            BrainageHUD.LOGGER.error("Could not save waypoints to {}", file, exception);
        }
    }

    public static Optional<Waypoint> find(final List<Waypoint> waypoints, final String name) {
        return waypoints.stream()
                .filter(waypoint -> waypoint.name.equalsIgnoreCase(name))
                .findFirst();
    }

    public static String nextQuickName(final List<Waypoint> waypoints) {
        for (int number = 1; ; number++) {
            final String name = "Waypoint " + number;
            if (find(waypoints, name).isEmpty()) {
                return name;
            }
        }
    }

    public static int nextColour(final List<Waypoint> waypoints) {
        return COLOURS[waypoints.size() % COLOURS.length];
    }

    private static Map<String, List<Waypoint>> load() {
        if (worlds != null) {
            return worlds;
        }

        worlds = new LinkedHashMap<>();
        final Path file = file();
        if (!Files.exists(file)) {
            return worlds;
        }

        try (Reader reader = Files.newBufferedReader(file)) {
            worlds.putAll(read(reader));
        } catch (IOException | JsonParseException exception) {
            // keep the unreadable file rather than overwriting it with an empty list on the next
            // save
            final Path backup = file.resolveSibling(file.getFileName() + ".unreadable");
            BrainageHUD.LOGGER.error(
                    "Could not read waypoints from {}; moving it to {}", file, backup, exception);
            try {
                Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveException) {
                BrainageHUD.LOGGER.error("Could not move {} aside", file, moveException);
            }
        }

        return worlds;
    }

    static Map<String, List<Waypoint>> read(final Reader reader) {
        final Map<String, List<Waypoint>> loaded = GSON.fromJson(reader, WORLDS_TYPE);
        if (loaded == null) {
            return new LinkedHashMap<>();
        }
        loaded.values().removeIf(Objects::isNull);
        loaded.forEach(
                (world, waypoints) -> {
                    final int before = waypoints.size();
                    waypoints.removeIf(WaypointStore::isIncomplete);
                    final int dropped = before - waypoints.size();
                    if (dropped > 0) {
                        BrainageHUD.LOGGER.warn(
                                "Dropped {} waypoint(s) without a name or dimension in {}",
                                dropped,
                                world);
                    }
                });
        return loaded;
    }

    private static boolean isIncomplete(final Waypoint waypoint) {
        // find() compares the name and the renderer the dimension, so an entry without them would
        // throw instead of being left out
        return waypoint == null || waypoint.name == null || waypoint.dimension == null;
    }

    private static Path file() {
        return Minecraft.getInstance()
                .gameDirectory
                .toPath()
                .resolve("config")
                .resolve(BrainageHUD.MOD_ID)
                .resolve("waypoints.json");
    }
}
