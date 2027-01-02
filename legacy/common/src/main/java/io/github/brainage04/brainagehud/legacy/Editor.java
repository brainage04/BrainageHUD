package io.github.brainage04.brainagehud.legacy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

/** One screen model for both the in-world editor and the Forge mod-list settings screen. */
final class Editor {
    enum Page { SETTINGS, RENDERER, OPTIONS, ENCHANT, MARKERS, PANEL, LAYOUT, WAYPOINTS, POINT, DELETE }
    private static final int ROW = 24;
    private static final String[] ANCHORS = {"TOP_LEFT", "TOP", "TOP_RIGHT", "LEFT", "CENTER", "RIGHT", "BOTTOM_LEFT", "BOTTOM", "BOTTOM_RIGHT"};
    private static final String[] SIDES = {"NONE", "ABOVE", "BELOW", "LEFT", "RIGHT"};
    private static final String[] FIELDS = {"Name", "X", "Y", "Z", "Color"};
    private static final int WHITE = 0xffffffff, GOLD = 0xffffcc55, MUTED = 0xffbbbbbb;
    private final LegacyHud hud;
    private final List<Entry> entries = new ArrayList<>();
    private final String[] text = new String[FIELDS.length];
    private Page page, root, panelParent;
    private Panel selected, dragging;
    private int width, height, first, left, right, dragX, dragY, focus;
    private boolean selectAll, visible;
    private Waypoints.Point original, draft;
    private String error;
    private Runnable undo;
    private String search = "";
    private boolean searching, help;
    private int waypoint = -1;
    boolean changed;

    Editor(LegacyHud hud) { this.hud = hud; }

    void open(Page page) {
        root = page;
        selected = null;
        undo = page == Page.WAYPOINTS ? null : hud.settings.snapshot();
        changed = searching = help = false;
        search = "";
        waypoint = -1;
        show(page);
    }

    private void show(Page next) {
        page = next;
        first = 0;
        focus = -1;
        error = null;
        dragging = null;
        hud.panels.dirty = true;
        rebuild();
    }

    private void rebuild() {
        entries.clear();
        switch (page) {
            case SETTINGS:
                add("Quality of Life", d -> show(Page.OPTIONS));
                add("Enchant Info", d -> show(Page.ENCHANT));
                add("Waypoints", d -> show(Page.MARKERS));
                // Use ModConfig's declaration order rather than the drawing order of the stacks.
                for (Map.Entry<String, JsonElement> entry : hud.settings.elements.entrySet()) {
                    for (Panel p : hud.panels.all) {
                        if (entry.getValue() != p.options) continue;
                        add(p.name, d -> {
                            if (d < 0) toggle(p.core, "enabled");
                            else { selected = p; panelParent = page; show(Page.PANEL); }
                        });
                    }
                }
                add("Renderer settings", d -> show(Page.RENDERER));
                if (!search.isEmpty()) {
                    String query = search.toLowerCase(Locale.ROOT);
                    entries.removeIf(row -> !row.name.toLowerCase(Locale.ROOT).contains(query));
                }
                break;
            case RENDERER: properties(hud.settings.renderer); break;
            case OPTIONS: case ENCHANT: case MARKERS:
                for (Map.Entry<String, JsonElement> entry : hud.settings.options.entrySet()) {
                    String key = entry.getKey();
                    if (key.equals("blacklistedEnchantmentIds")) continue;
                    Page group = key.equals("highlightMaxLevelEnchants") ? Page.ENCHANT
                            : key.contains("Toggle") || key.endsWith("OnStartup") || key.equals("fullbright")
                            ? Page.OPTIONS : Page.MARKERS;
                    if (group == page && entry.getValue().isJsonPrimitive()) setting(hud.settings.options, key, label(key));
                }
                break;
            case PANEL:
                setting(selected.core, "enabled", "Enabled");
                setting(selected.core, "elementAnchor", "Anchor");
                setting(selected.core, "x", "X offset");
                setting(selected.core, "y", "Y offset");
                add("Link to: " + selected.link.get("element").getAsString(), this::link);
                setting(selected.link, "side", "Link side");
                properties(selected.options);
                properties(selected.overrides);
                for (String key : new String[] {"padding", "maxWidth", "textColour", "backdropOpacity"}) {
                    JsonObject data = selected.overrides.getAsJsonObject(key);
                    setting(data, "enabled", "Override " + label(key));
                    if (data.get("enabled").getAsBoolean()) number(data, "value", label(key), key);
                }
                for (Map.Entry<String, JsonElement> line : selected.lines.entrySet()) {
                    if (!line.getValue().isJsonObject()) continue;
                    JsonObject values = line.getValue().getAsJsonObject();
                    String prefix = label(line.getKey()) + ": ";
                    if (line.getKey().equals("numbers")) {
                        setting(values, "size", prefix + "Scale (%)");
                    } else {
                        if (values.has("showName")) setting(values, "showName", prefix + "Show name");
                        if (values.has("gap")) setting(values, "gap", prefix + "Gap");
                    }
                }
                break;
            case WAYPOINTS:
                add("World Center", d -> waypoint = 0);
                for (Waypoints.Point point : hud.waypoints.current()) {
                    int index = entries.size();
                    add(point.name, d -> waypoint = index);
                }
                if (waypoint >= entries.size()) waypoint = -1;
                break;
            case POINT:
                for (int i = 0; i < text.length; i++) {
                    final int index = i;
                    add(FIELDS[i], d -> focus(index));
                }
                add("Visible: " + (visible ? "On" : "Off"), d -> { visible = !visible; rebuild(); });
                add("§aSave waypoint", d -> savePoint());
                if (original != null) add("§cDelete...", d -> show(Page.DELETE));
                break;
            case DELETE:
                add("§cDelete " + original.name, d -> {
                    if (hud.waypoints.remove(original)) show(Page.WAYPOINTS);
                    else error = "Could not save waypoints.";
                });
                add("Cancel", d -> show(Page.WAYPOINTS));
                break;
            case LAYOUT: break;
        }
    }

    private void add(String label, IntConsumer change) { entries.add(new Entry(label, change)); }

    private void properties(JsonObject object) {
        for (Map.Entry<String, JsonElement> e : object.entrySet()) {
            String key = e.getKey();
            if (!e.getValue().isJsonPrimitive()) continue;
            switch (key) {
                // These require client features not present in this version, or a command of their own.
                case "showWindCharges": case "showOffHand": case "showVanillaStatusEffects": case "hideVanillaStatusEffects":
                case "hasSwitchedSubtitlesOn": case "blacklistedEnchantmentIds":
                    continue;
                default: setting(object, key, label(key));
            }
        }
    }

    private static String label(String key) {
        return Character.toUpperCase(key.charAt(0)) + key.substring(1).replaceAll("([A-Z])", " $1");
    }

    private void setting(JsonObject object, String key, String label) {
        JsonElement value = object.get(key);
        if (value.getAsJsonPrimitive().isBoolean()) {
            add(label + (value.getAsBoolean() ? ": §aOn" : ": §cOff"), d -> toggle(object, key));
        } else if (value.getAsJsonPrimitive().isNumber()) {
            number(object, key, label, key);
        } else {
            String[] choices;
            switch (key) {
                case "elementAnchor": choices = ANCHORS; break;
                case "side": choices = SIDES; break;
                case "textAlignment": choices = new String[] {"AUTOMATIC", "LEFT", "CENTER", "RIGHT", "EDGES", "GLOBAL"}; break;
                case "textStyle": choices = new String[] {"BACKDROP", "SHADOW", "OUTLINE", "GLOBAL"}; break;
                case "numberSpacing": choices = new String[] {"OFF", "SPACES", "FILL", "GLOBAL"}; break;
                case "clicksPerSecondFormat": choices = new String[] {"NONE", "LEFT_CLICK", "RIGHT_CLICK", "BOTH"}; break;
                case "durabilityFormat": choices = new String[] {"NONE", "FIRST_NUMBER", "BOTH_NUMBERS", "PERCENTAGE"}; break;
                default: return;
            }
            add(label + ": " + value.getAsString(), d -> {
                int n = choices.length;
                if (object == hud.settings.renderer && choices[n - 1].equals("GLOBAL")) n--;
                object.addProperty(key, choices[Math.floorMod(Arrays.asList(choices).indexOf(value.getAsString()) + d, n)]);
                update();
            });
        }
    }

    private void number(JsonObject object, String key, String label, String kind) {
        int current = object.get(key).getAsInt();
        if (kind.toLowerCase(Locale.ROOT).endsWith("colour")) {
            add(label + ": #" + String.format("%06X", current & 0xffffff), d -> {
                int[] palette = Waypoints.COLOURS;
                int i = 0;
                while (i < palette.length && palette[i] != current) i++;
                object.addProperty(key, palette[Math.floorMod(i + d, palette.length)]);
                update();
            });
        } else if (kind.equals("fullbright")) {
            float light = object.get(key).getAsFloat();
            add(label + ": " + light, d -> {
                object.addProperty(key, HudLayout.clamp(Math.round(light * 10) + d, -10, 10) / 10f);
                update();
            });
        } else {
            add(label + ": " + current, d -> {
                int min = 0, max = 100, step = 1;
                if (kind.endsWith("ecimalPlaces")) max = 6;
                else if (kind.equals("size")) { min = 50; step = 5; }
                else if (kind.endsWith("calePercent")) { min = 50; max = kind.equals("scalePercent") ? 300 : 200; step = 5; }
                else if (kind.endsWith("IntervalsTracked") || kind.equals("fadeSeconds")) { min = 1; max = 30; }
                else if (kind.equals("updatePingTickInterval") || kind.equals("maxEntries")) { min = 1; max = 20; }
                else if (kind.endsWith("Opacity")) step = 5;
                else if (kind.endsWith("Width")) { max = 1000; step = 10; }
                else if (kind.equals("x") || kind.equals("y")) { min = -4096; max = 4096; }
                else if (kind.equals("screenMargin")) max = 50;
                else if (kind.endsWith("adding") || kind.equals("gap")) max = 16;
                else min = 1;
                object.addProperty(key, HudLayout.clamp(current + d * step, min, max));
                update();
            });
        }
    }

    private void link(int d) {
        List<String> options = new ArrayList<>();
        options.add("");
        for (Panel panel : hud.panels.all) if (panel != selected) options.add(panel.name);
        int i = Math.floorMod(options.indexOf(selected.link.get("element").getAsString()) + d, options.size());
        selected.link.addProperty("element", options.get(i));
        if (i == 0) selected.link.addProperty("side", "NONE");
        else if (selected.link.get("side").getAsString().equals("NONE")) selected.link.addProperty("side", "BELOW");
        update();
    }

    private void toggle(JsonObject object, String key) {
        object.addProperty(key, !object.get(key).getAsBoolean());
        update();
    }

    private void update() {
        changed = hud.panels.dirty = true;
        rebuild();
    }

    private void edit(Waypoints.Point point) {
        original = point;
        draft = hud.waypoints.create();
        Waypoints.Point p = point == null ? draft : point;
        draft.dimension = p.dimension;
        visible = p.visible;
        text[0] = p.name;
        text[1] = Integer.toString(p.x);
        text[2] = Integer.toString(p.y);
        text[3] = Integer.toString(p.z);
        text[4] = String.format("%06X", p.colour & 0xffffff);
        show(Page.POINT);
        focus(0);
    }

    private void focus(int index) { focus = index; selectAll = true; }

    private void savePoint() {
        draft.name = text[0];
        draft.visible = visible;
        try {
            draft.x = Integer.parseInt(text[1]);
            draft.y = Integer.parseInt(text[2]);
            draft.z = Integer.parseInt(text[3]);
        } catch (NumberFormatException invalid) {
            error = "Coordinates must be 32-bit whole numbers.";
            return;
        }
        if (!text[4].matches("[0-9a-fA-F]{6}")) { error = "Enter a six-digit RGB color."; return; }
        draft.colour = Integer.parseInt(text[4], 16);
        error = hud.waypoints.store(original, draft);
        if (error == null) show(Page.WAYPOINTS);
    }

    private int top() { return page == Page.SETTINGS ? 66 : 32; }
    private int footer() { return height - (page == Page.WAYPOINTS ? 50 : 26); }
    private int capacity() { return Math.max(1, (footer() - top() - 4) / ROW); }
    private int halfButton() { return Math.min(190, (width - 16) / 2) & ~1; }
    private int listButton() { return Math.min(74, (width - 24) / 4) & ~1; }
    private String title() {
        switch (page) {
            case SETTINGS: return "BrainageHUD Config Editor";
            case RENDERER: return "HudRendererLib Config Editor";
            case OPTIONS: return "Quality of Life";
            case ENCHANT: return "Enchant Info";
            case MARKERS: case WAYPOINTS: return "Waypoints";
            case PANEL: return selected.name;
            case POINT: return original == null ? "New waypoint" : "Edit waypoint";
            case DELETE: return "Delete waypoint?";
            default: return "Element editor";
        }
    }

    void draw(HudCanvas c, int w, int h, int mx, int my) {
        width = w;
        height = h;
        left = page == Page.WAYPOINTS ? Math.max(5, w / 2 - 150) : Math.min(24, w / 12);
        right = w - left;
        if (page == Page.LAYOUT) {
            if (dragging != null) move(mx - dragX, my - dragY);
            hud.panels.draw(c, w, h, true);
            for (Panel p : hud.panels.all) {
                if (!p.visible()) continue;
                if (p != selected && !p.contains(mx, my)) continue;
                int colour = p == selected ? GOLD : WHITE;
                c.fill(p.left, p.top, p.width, 1, colour);
                c.fill(p.left, p.top + p.height - 1, p.width, 1, colour);
                c.fill(p.left, p.top, 1, p.height, colour);
                c.fill(p.left + p.width - 1, p.top, 1, p.height, colour);
            }
            int y = h - 64;
            c.button("Undo & Close", w / 2 - 79, y, 76, true, mx, my);
            c.button("Save & Close", w / 2 + 3, y, 76, true, mx, my);
            c.button("Help", w / 2 - 79, y + 24, 158, true, mx, my);
            if (help) {
                c.fill(w / 2 - 134, h / 2 - 34, 268, 36, 0xbb000000);
                center(c, "Drag a panel or nudge it with the arrow keys.", h / 2 - 26, WHITE);
                center(c, "Right-click for settings. Esc undoes changes.", h / 2 - 12, WHITE);
            }
            if (error != null) center(c, error, h / 2 + 12, 0xffff5555);
            return;
        }
        c.fill(0, 0, w, h, 0x55000000);
        c.fill(0, 30, w, footer() - 34, 0x66000000);
        center(c, title(), 11, WHITE);
        if (page == Page.SETTINGS) {
            int x = Math.max(left, w / 2 - 250);
            c.fill(x, 40, w - 2 * x, 18, searching ? WHITE : 0xff888888);
            c.fill(x + 1, 41, w - 2 * x - 2, 16, 0xff000000);
            c.text(searching ? search + "_" : search.isEmpty() ? "Search..." : search,
                    x + 4, 45, !searching && search.isEmpty() ? MUTED : WHITE, false);
        }
        first = HudLayout.clamp(first, 0, Math.max(0, entries.size() - capacity()));
        int end = Math.min(entries.size(), first + capacity());
        for (int i = first; i < end; i++) {
            int y = top() + (i - first) * ROW;
            boolean hover = mx >= left && mx < right && my >= y && my < y + ROW;
            if (page == Page.WAYPOINTS && i == waypoint) c.fill(left, y, right - left, ROW - 1, 0x77999999);
            else if (hover) c.fill(left, y, right - left, ROW - 1, 0x33ffffff);
            String line = entries.get(i).name;
            if (page == Page.SETTINGS) line = "+  " + line;
            if (page == Page.WAYPOINTS) {
                Waypoints.Point point = i == 0 ? null : hud.waypoints.current().get(i - 1);
                boolean shown = point == null ? hud.settings.on("showWorldCentre") : point.visible;
                c.text(point == null ? "0, 63, 0, every dimension" : point.location(), left + 5, y + 13, MUTED, true);
                if (!shown) line = "§7" + line + " (hidden)";
            }
            if (page == Page.POINT && i < text.length) {
                line += ": " + (focus == i && selectAll ? "§b" : "") + text[i] + (focus == i ? "_" : "");
            }
            int limit = right - left - 10;
            if (c.width(line) > limit) {
                while (line.length() > 1 && c.width(line + "...") > limit) line = line.substring(0, line.length() - 1);
                line += "...";
            }
            c.text(line, left + 5, y + (page == Page.WAYPOINTS ? 2 : 7), focus == i ? GOLD : WHITE, true);
        }
        if (entries.size() > capacity()) {
            int track = footer() - top() - 4;
            int thumb = Math.max(12, track * capacity() / entries.size());
            c.fill(w - 10, top(), 6, track, 0xff000000);
            c.fill(w - 10, top() + (track - thumb) * first / (entries.size() - capacity()), 6, thumb, 0xffaaaaaa);
        }
        if (page == Page.WAYPOINTS) {
            if (entries.size() == 1) {
                String hint = "No waypoints of your own yet. Press Add, or the Create Waypoint key in game.";
                center(c, c.width(hint) <= w - 16 ? hint : "No waypoints of your own yet. Press Add to create one.", h / 2 - 20, MUTED);
            }
            int size = listButton(), x = w / 2 - 2 * size - 6;
            boolean shown = waypoint <= 0 ? hud.settings.on("showWorldCentre") : hud.waypoints.current().get(waypoint - 1).visible;
            c.button("Add", x, footer(), size, true, mx, my);
            c.button("Edit", x + size + 4, footer(), size, waypoint > 0, mx, my);
            c.button(shown ? "Hide" : "Show", x + 2 * (size + 4), footer(), size, waypoint >= 0, mx, my);
            c.button("Delete", x + 3 * (size + 4), footer(), size, waypoint > 0, mx, my);
            c.button("Done", w / 2 - 100, h - 26, 200, true, mx, my);
        } else if (page == root) {
            int size = halfButton();
            c.button("Cancel", w / 2 - size - 3, footer(), size, true, mx, my);
            c.button("Save & Quit", w / 2 + 3, footer(), size, changed, mx, my);
        } else {
            c.button(page == Page.POINT ? "Cancel" : "Done", w / 2 - 100, footer(), 200, true, mx, my);
        }
        if (error != null) center(c, error, footer() - 12, 0xffff5555);
    }

    private void center(HudCanvas c, String line, int y, int colour) {
        c.text(line, (width - c.width(line)) / 2, y, colour, true);
    }

    private boolean finish(boolean save) {
        if (changed) {
            if (!save && undo != null) undo.run();
            else if (!hud.settings.save()) {
                error = "Could not save settings.";
                return false;
            }
            changed = false;
            hud.panels.dirty = true;
        }
        return true;
    }

    private void waypointAction(int action) {
        Waypoints.Point point = waypoint > 0 ? hud.waypoints.current().get(waypoint - 1) : null;
        if (action == 0) edit(null);
        else if (action == 1 && point != null) edit(point);
        else if (action == 2 && waypoint >= 0) {
            if (point == null) toggle(hud.settings.options, "showWorldCentre");
            else {
                point.visible = !point.visible;
                if (!hud.waypoints.save()) {
                    point.visible = !point.visible;
                    error = "Could not save waypoints.";
                }
            }
        } else if (action == 3 && point != null) {
            original = point;
            show(Page.DELETE);
        }
    }

    boolean click(int x, int y, int button) {
        int cx = width / 2;
        if (page == Page.SETTINGS) {
            int border = Math.max(left, cx - 250);
            searching = x >= border && x < width - border && y >= 40 && y < 58;
            if (searching) return false;
        }
        if (page == Page.LAYOUT) {
            if (x >= cx - 79 && x < cx + 79) {
                int dy = y - height + 64;
                if (dy >= 0 && dy < 20 && (x < cx - 3 || x >= cx + 3)) return finish(x >= cx);
                if (dy >= 24 && dy < 44) { help = !help; return false; }
            }
            for (int i = hud.panels.all.size() - 1; i >= 0; i--) {
                Panel p = hud.panels.all.get(i);
                if (!p.visible() || !p.contains(x, y)) continue;
                selected = p;
                if (button == 1) { panelParent = page; show(Page.PANEL); }
                else {
                    dragging = p;
                    dragX = x - p.left;
                    dragY = y - p.top;
                }
                break;
            }
        } else if (y >= footer()) {
            if (page == Page.WAYPOINTS && y < footer() + 20) {
                int size = listButton(), offset = x - cx + 2 * size + 6;
                if (offset >= 0 && offset < 4 * (size + 4) && offset % (size + 4) < size) {
                    waypointAction(offset / (size + 4));
                }
            } else if (y >= height - 26 && y < height - 6) {
                if (page != root || page == Page.WAYPOINTS) {
                    if (x >= cx - 100 && x < cx + 100) return key((char) 0, 1);
                } else {
                    if (x >= cx - halfButton() - 3 && x < cx - 3) return finish(false);
                    if (x >= cx + 3 && x < cx + 3 + halfButton() && changed) return finish(true);
                }
            }
        } else if (x >= left && x < right && y >= top() && y < top() + capacity() * ROW) {
            int i = (y - top()) / ROW + first;
            if (i < entries.size()) entries.get(i).change.accept(button == 1 ? -1 : 1);
        }
        return false;
    }

    /** The width the selected panel has as the root of the stack that stays linked to it. */
    private int detachedWidth(Panel root) {
        if (root.ownSize()) return root.ownWidth;
        int result = root.ownWidth;
        for (Panel p : hud.panels.all) {
            if (p == root || !p.visible() || p.ownSize()) continue;
            Panel cursor = p;
            while (cursor.parent != null && (cursor.side.equals("ABOVE") || cursor.side.equals("BELOW"))) {
                cursor = cursor.parent;
                if (cursor == root) {
                    result = Math.max(result, p.ownWidth);
                    break;
                }
            }
        }
        return result;
    }

    private void move(int x, int y) {
        Panel p = selected;
        int movedWidth = detachedWidth(p);
        int start = p.constrain(x, width, movedWidth), top = p.constrain(y, height, p.height);
        if (p.left == start && p.top == top) return;
        if (p.axisX == 1 && p.axisY != 0) {
            // Detach from the crosshair/hotbar; subsequent offsets are literal pixels.
            p.core.addProperty("elementAnchor", "TOP_LEFT");
            p.axisX = p.axisY = 0;
        }
        p.link.addProperty("element", "");
        p.link.addProperty("side", "NONE");
        p.core.addProperty("x", start - HudLayout.align(p.axisX, width, movedWidth));
        p.core.addProperty("y", top - HudLayout.align(p.axisY, height, p.height));
        changed = hud.panels.dirty = true;
    }

    void release() { dragging = null; }
    void scroll(int direction) { first = HudLayout.clamp(first - Integer.signum(direction) * 3, 0, Math.max(0, entries.size() - capacity())); }

    boolean key(char typed, int keyCode) {
        if (keyCode == 1) {
            if (page == root) return finish(page == Page.WAYPOINTS);
            if (page == Page.DELETE) show(Page.WAYPOINTS);
            else if (page == Page.POINT) show(Page.WAYPOINTS);
            else if (page == Page.PANEL) show(panelParent);
            else show(root);
        } else if (page == Page.SETTINGS && searching) {
            if (keyCode == 14) search = search.substring(0, Math.max(0, search.length() - 1));
            else if (typed >= ' ' && typed != 127 && typed != '§' && search.length() < 40) search += typed;
            else return false;
            first = 0;
            rebuild();
        } else if (page == Page.POINT) {
            if (keyCode == 28 || keyCode == 156) savePoint();
            else if (keyCode == 15) focus((focus + 1) % text.length);
            else if (focus >= 0) {
                String current = selectAll ? "" : text[focus];
                if (keyCode == 14) text[focus] = current.substring(0, Math.max(0, current.length() - 1));
                else if (typed >= ' ' && typed != 127 && typed != '§' && current.length() < 64) text[focus] = current + typed;
                else return false;
                selectAll = false;
            }
        } else if (page == Page.LAYOUT && selected != null) {
            int dx = keyCode == 203 ? -1 : keyCode == 205 ? 1 : 0;
            int dy = keyCode == 200 ? -1 : keyCode == 208 ? 1 : 0;
            if (dx != 0 || dy != 0) move(selected.left + dx, selected.top + dy);
        } else if (keyCode == 200 || keyCode == 208) scroll(keyCode == 200 ? 1 : -1);
        return false;
    }

    private static final class Entry {
        final String name;
        final IntConsumer change;
        Entry(String name, IntConsumer change) { this.name = name; this.change = change; }
    }
}
