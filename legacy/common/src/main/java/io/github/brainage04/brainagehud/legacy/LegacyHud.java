package io.github.brainage04.brainagehud.legacy;

import com.google.gson.JsonObject;
import io.github.brainage04.brainagehud.shared.EnumMovementState;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Loader-independent client entry point. All input, sampling and rendering runs on the client thread. */
public final class LegacyHud {
    public final HudFrame frame = new HudFrame();
    final Settings settings;
    final Waypoints waypoints;
    final History history = new History();
    final Panels panels;
    private final Editor editor;
    private final Set<String> blacklist = new LinkedHashSet<>();
    private boolean sprint, sneak;

    public LegacyHud(File configDir) {
        settings = new Settings(configDir);
        waypoints = new Waypoints(settings, frame);
        panels = new Panels(this);
        editor = new Editor(this);
        sprint = settings.on("sprintOnStartup") && settings.on("enableToggleSprint");
        sneak = settings.on("sneakOnStartup") && settings.on("enableToggleSneak");
        for (String id : settings.options.get("blacklistedEnchantmentIds").getAsString().split(",")) {
            if (!id.trim().isEmpty()) blacklist.add(normalize(id));
        }
    }

    public void toggleSprint() {
        sprint = settings.on("enableToggleSprint") && !sprint;
        panels.dirty = true;
    }

    public void toggleSneak() {
        sneak = settings.on("enableToggleSneak") && !sneak;
        panels.dirty = true;
    }

    public boolean sprintToggled() { return sprint && settings.on("enableToggleSprint"); }
    public boolean sneakToggled() { return sneak && settings.on("enableToggleSneak"); }
    public boolean highlightMaxLevelEnchants() { return settings.on("highlightMaxLevelEnchants"); }
    public boolean gpuTimingEnabled() {
        JsonObject performance = settings.panel("performance");
        return performance.getAsJsonObject("coreSettings").get("enabled").getAsBoolean()
                && (performance.get("showGpuUsage").getAsBoolean() || performance.get("showGpuFrameTime").getAsBoolean());
    }
    public float fullbright() { return Math.max(-1f, Math.min(1f, settings.options.get("fullbright").getAsFloat())); }

    EnumMovementState movement() {
        return EnumMovementState.of(frame.moving, frame.sprinting, frame.sneaking, sprintToggled(), sneakToggled());
    }

    public void tick() {
        history.tick(this);
        panels.dirty = true;
    }

    public void leftClick() { history.left.addLast(System.nanoTime()); }
    public void rightClick() { history.right.addLast(System.nanoTime()); }
    public void timePacket(long totalWorldTime) {
        history.timePacket(totalWorldTime, System.nanoTime(), settings.panel("network").get("tpsIntervalsTracked").getAsInt());
    }
    public void sound(String name, double x, double y, double z, float volume, boolean looping) {
        if (settings.panel("subtitles").getAsJsonObject("coreSettings").get("enabled").getAsBoolean()) {
            history.sound(name, x, y, z, volume, looping);
        }
    }

    public void disconnect() {
        frame.world = null;
        frame.clearLists();
        frame.previousInventory.clear();
        history.reset();
        panels.disconnect();
    }

    public void draw(HudCanvas canvas, int width, int height) { panels.draw(canvas, width, height, false); }
    public void drawWaypoints(WaypointRenderer renderer) { waypoints.draw(renderer); }
    public void openSettings() { editor.open(Editor.Page.SETTINGS); }
    public void openRenderer() { editor.open(Editor.Page.RENDERER); }
    public void openEditor() { editor.open(Editor.Page.LAYOUT); }
    public void openWaypoints() { editor.open(Editor.Page.WAYPOINTS); }
    public String createWaypoint() { return waypoints.add(waypoints.create()); }
    public void drawEditor(HudCanvas canvas, int width, int height, int mouseX, int mouseY) {
        editor.draw(canvas, width, height, mouseX, mouseY);
    }
    public boolean click(int x, int y, int button) { return editor.click(x, y, button); }
    public void release() { editor.release(); }
    public void scroll(int direction) { editor.scroll(direction); }
    public boolean key(char typed, int keyCode) { return editor.key(typed, keyCode); }
    public void close() {
        editor.release();
        if (!settings.on("enableToggleSprint")) sprint = false;
        if (!settings.on("enableToggleSneak")) sneak = false;
        if (editor.changed) settings.save();
        editor.changed = false;
        panels.dirty = true;
    }

    public boolean toggleCompact() {
        JsonObject enchant = settings.panel("enchantInfo");
        boolean enabled = !enchant.get("compactMode").getAsBoolean();
        enchant.addProperty("compactMode", enabled);
        settings.write("elements", settings.elements);
        panels.dirty = true;
        return enabled;
    }

    public List<String> waypointNames() {
        List<Waypoints.Point> points = waypoints.current();
        List<String> names = new ArrayList<>(points.size());
        for (Waypoints.Point point : points) names.add(point.name);
        return names;
    }

    public Iterable<String> blacklistedIds() { return Collections.unmodifiableSet(blacklist); }

    /** Null means the adapter must open the requested GUI after the chat screen has closed. */
    public String command(String name, String[] args) {
        switch (name.toLowerCase(Locale.ROOT)) {
            case "waypoints":
                if (args.length > 0) return waypoints.command(args);
                openWaypoints();
                return null;
            case "fullbright":
                if (args.length == 1) {
                    try {
                        float amount = Float.parseFloat(args[0]);
                        if (amount >= -1 && amount <= 1) {
                            settings.options.addProperty("fullbright", amount);
                            return settings.write("legacy", settings.options) ? "Fullbright set to " + amount + "." : "Cannot save fullbright.";
                        }
                    } catch (NumberFormatException invalid) {
                        return "Fullbright needs a number from -1 to 1.";
                    }
                }
                return "Usage: /fullbright <amount from -1 to 1>";
            case "blacklistedenchants": return blacklist(args);
            case "inventorystats":
                if (frame.inventoryStats != null) return frame.inventoryStats.get();
                if (frame.inventory.isEmpty()) return "Your inventory is empty.";
                StringBuilder text = new StringBuilder("Inventory stats:");
                for (Map.Entry<String, HudFrame.Count> item : frame.inventory.entrySet()) {
                    text.append("\n").append(item.getKey()).append(": ").append(item.getValue().total);
                    if (item.getValue().slots.size() > 1) text.append(' ').append(item.getValue().slots);
                }
                return text.toString();
            default: return "Unknown BrainageHUD command: " + name;
        }
    }

    private static String normalize(String id) {
        String clean = id.trim().toLowerCase(Locale.ROOT);
        return clean.contains(":") ? clean : "minecraft:" + clean;
    }

    public boolean blacklisted(String id) { return blacklist.contains(normalize(id)); }

    private String blacklist(String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("query")) {
            return blacklist.isEmpty() ? "No blacklisted enchantments." : "Blacklisted enchantments: " + String.join(", ", blacklist);
        }
        if (args.length != 2 || !(args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove"))) {
            return "Usage: /blacklistedenchants add <id> | remove <id> | query";
        }
        String id = normalize(args[1]);
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) return "Invalid enchantment ID.";
        boolean add = args[0].equalsIgnoreCase("add");
        if (!(add ? blacklist.add(id) : blacklist.remove(id))) return add ? "Already blacklisted." : "Not blacklisted.";
        settings.options.addProperty("blacklistedEnchantmentIds", String.join(", ", blacklist));
        panels.dirty = true;
        if (!settings.write("legacy", settings.options)) return "Cannot save blacklisted enchantments.";
        return (add ? "Blacklisted " : "Removed ") + id + ".";
    }
}
