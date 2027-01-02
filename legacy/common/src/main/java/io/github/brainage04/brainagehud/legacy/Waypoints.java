package io.github.brainage04.brainagehud.legacy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Waypoints {
    static final int[] COLOURS = {
        0xff5555, 0x55ff55, 0x5555ff, 0xffff55, 0xff55ff, 0x55ffff,
        0xffaa00, 0xaa00aa, 0x00aaaa, 0xffffff, 0xaaaaaa, 0x00aa00
    };
    private static final Pattern ARGS = Pattern.compile("(?:\"([^\"]+)\"|([^\\s\"]+))(?: +(-?\\d+) +(-?\\d+) +(-?\\d+))?");
    private static final String USAGE = "Usage: /waypoints add <name> [x y z] | remove <name> | list";
    private final Map<String, List<Point>> worlds = new LinkedHashMap<>();
    private final Settings settings;
    private final HudFrame frame;

    Waypoints(Settings settings, HudFrame frame) {
        this.settings = settings;
        this.frame = frame;
        Path path = settings.file("waypoints");
        boolean migrate = !Files.exists(path);
        if (migrate) path = settings.oldDirectory.resolve("waypoints.json");
        if (!Files.exists(path)) return;
        JsonObject root = settings.read(path);
        if (root == null) return;
        Map<String, List<Point>> loaded = new LinkedHashMap<>();
        try {
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (!e.getValue().isJsonArray()) continue;
                List<Point> entries = Settings.GSON.fromJson(e.getValue(), new TypeToken<List<Point>>() {}.getType());
                entries.removeIf(p -> p == null || p.name == null || p.name.trim().isEmpty());
                loaded.put(e.getKey(), entries);
            }
        } catch (RuntimeException error) {
            settings.protect(path, error);
            return;
        }
        worlds.putAll(loaded);
        if (migrate) save();
    }

    List<Point> current() {
        if (frame.world == null || frame.world.isEmpty()) return Collections.emptyList();
        return worlds.computeIfAbsent(frame.world, ignored -> new ArrayList<>());
    }

    Point find(String name) {
        for (Point p : current()) if (p.name.equalsIgnoreCase(name)) return p;
        return null;
    }

    Point create() {
        Point p = new Point();
        int n = 1;
        do { p.name = "Waypoint " + n++; } while (find(p.name) != null);
        p.x = (int) Math.floor(frame.x);
        p.y = (int) Math.floor(frame.y);
        p.z = (int) Math.floor(frame.z);
        p.dimension = frame.dimension;
        p.colour = COLOURS[current().size() % COLOURS.length];
        return p;
    }

    boolean save() { return settings.write("waypoints", worlds); }

    String store(Point original, Point point) {
        if (frame.world == null || frame.world.isEmpty()) return "Join a world first.";
        point.name = point.name.trim();
        if (point.name.isEmpty() || point.name.length() > 64) return "Waypoint names must contain 1 to 64 characters.";
        if (point.name.chars().anyMatch(c -> c == '"' || c == '§' || Character.isISOControl(c))) {
            return "Waypoint names cannot contain quotes or formatting codes.";
        }
        Point same = find(point.name);
        if (same != null && same != original) return "A waypoint with that name already exists.";
        List<Point> points = current();
        int index = points.indexOf(original);
        if (index < 0) points.add(point);
        else points.set(index, point);
        if (save()) return null;
        if (index < 0) points.remove(point);
        else points.set(index, original);
        return "Could not save waypoints.";
    }

    boolean remove(Point point) {
        List<Point> points = current();
        int index = points.indexOf(point);
        if (index == -1) return false;
        points.remove(index);
        if (save()) return true;
        points.add(index, point);
        return false;
    }

    String command(String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("list")) {
            StringBuilder list = new StringBuilder("Waypoints:");
            for (Point p : current()) {
                list.append("\n - ").append(p.name).append(" ").append(p.location());
                if (!p.visible) list.append(" [hidden]");
            }
            return current().isEmpty() ? "No waypoints in this world." : list.toString();
        }
        if (args.length < 2) return USAGE;
        Matcher m = ARGS.matcher(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        if (!m.matches()) return USAGE;
        String name = m.group(1) != null ? m.group(1) : m.group(2);
        if (args[0].equalsIgnoreCase("remove") && m.group(3) == null) {
            Point point = find(name);
            if (point == null) return "Unknown waypoint: " + name;
            return remove(point) ? "Removed waypoint " + name + "." : "Could not save waypoints.";
        }
        if (!args[0].equalsIgnoreCase("add")) return USAGE;
        Point p = create();
        p.name = name;
        if (m.group(3) != null) {
            try {
                p.x = Integer.parseInt(m.group(3));
                p.y = Integer.parseInt(m.group(4));
                p.z = Integer.parseInt(m.group(5));
            } catch (NumberFormatException invalid) {
                return "Coordinates must be 32-bit whole numbers.";
            }
        }
        return add(p);
    }

    String add(Point point) {
        String problem = store(null, point);
        return problem == null ? "Created waypoint " + point.name + "." : problem;
    }

    void draw(WaypointRenderer renderer) {
        if (frame.world == null || !settings.on("showInWorld")) return;
        boolean beam = settings.on("showBeams"), marker = settings.on("showMarkers"), label = settings.on("showLabels");
        if (!beam && !marker && !label) return;
        boolean names = settings.on("alwaysShowNames");
        float scale = HudLayout.clamp(settings.options.get("labelScalePercent").getAsInt(), 50, 200) / 100f;
        if (settings.on("showWorldCentre")) renderer.draw(0, 63, 0, settings.options.get("worldCentreColour").getAsInt(),
                "World Center", beam, marker, label, names, scale);
        for (Point p : current()) {
            if (p.visible && p.dimension == frame.dimension) {
                renderer.draw(p.x, p.y, p.z, p.colour, p.name, beam, marker, label, names, scale);
            }
        }
    }

    static final class Point {
        String name;
        int x, y, z, dimension;
        int colour = 0xffffff;
        boolean visible = true;

        String location() {
            String dim = dimension == 0 ? "Overworld" : dimension == -1 ? "Nether" : dimension == 1 ? "The End" : "DIM " + dimension;
            return x + ", " + y + ", " + z + " (" + dim + ")";
        }
    }
}
