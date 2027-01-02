package io.github.brainage04.brainagehud.legacy;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Measures label/value spans independently so that EDGES needs no fabricated spacing glyphs. */
final class Panel {
    private static final Pattern CODES = Pattern.compile("\u00a7.");
    private static final Pattern NUMBER = Pattern.compile("[+-]?[0-9]+(?:[.,][0-9]+)?");
    final String id, name;
    final JsonObject options, core, link, overrides, lines;
    private final Settings settings;
    private final List<Row> rows = new ArrayList<>();
    private final boolean pairs;
    private final boolean plainLabels;
    private int count, maxWidth, rowWidth, rowHeight, slotWidth, iconY, arrowRoom;
    int left, top, width, height, ownWidth, padding, colour, background, axisX, axisY;
    int iconSize, iconGap;
    String side, alignment, spacing;
    private String configuredAlignment;
    boolean shadow, outline, positioned;
    float scale;
    Panel parent;

    Panel(Settings settings, String id) {
        this.settings = settings;
        this.id = id;
        plainLabels = id.equals("toggleSprint") || id.equals("dateTime");
        options = settings.panel(id);
        core = options.getAsJsonObject("coreSettings");
        name = core.get("elementName").getAsString();
        link = core.getAsJsonObject("link");
        overrides = core.getAsJsonObject("elementOverrides");
        lines = overrides.getAsJsonObject("lines").getAsJsonObject("lines");
        switch (id) {
            case "position": case "network": case "performance": case "motion":
            case "food": case "projectile": case "entity": case "toggleSprint": case "armourInfo":
                pairs = true;
                break;
            default:
                pairs = false;
        }
    }

    boolean on(String key) { return options.get(key).getAsBoolean(); }
    int value(String key) { return options.get(key).getAsInt(); }
    String string(String key) { return options.get(key).getAsString(); }
    boolean enabled() { return core.get("enabled").getAsBoolean(); }
    boolean visible() { return height > 0; }
    boolean edges() { return alignment.equals("EDGES"); }
    boolean contains(int x, int y) { return x >= left && x < left + width && y >= top && y < top + height; }

    private String style(String key) {
        String local = overrides.get(key).getAsString();
        return local.equals("GLOBAL") ? settings.renderer.get(key).getAsString() : local;
    }

    int number(String key, String global) {
        JsonObject local = overrides.getAsJsonObject(key);
        return local.get("enabled").getAsBoolean() ? local.get("value").getAsInt() : settings.renderer.get(global).getAsInt();
    }

    private int line(String key, String property, int fallback) {
        if (!lines.has(key) || !lines.get(key).isJsonObject()) return fallback;
        JsonObject data = lines.getAsJsonObject(key);
        return data.has(property) ? data.get(property).getAsInt() : fallback;
    }

    boolean showName(String key) {
        if (!lines.has(key) || !lines.get(key).isJsonObject()) return true;
        JsonObject data = lines.getAsJsonObject(key);
        return !data.has("showName") || data.get("showName").getAsBoolean();
    }

    private float numberScale() { return HudLayout.clamp(line("numbers", "size", 100), 50, 100) / 100f; }

    private boolean besideHotbar() {
        return id.equals("armourInfo") && axisX == 1 && axisY == 2 && side.equals("NONE")
                && core.get("x").getAsInt() == 0 && core.get("y").getAsInt() == 0;
    }

    void begin(int screenWidth) {
        String anchor = core.get("elementAnchor").getAsString();
        axisX = anchor.contains("RIGHT") ? 2 : anchor.contains("LEFT") ? 0 : 1;
        axisY = anchor.contains("BOTTOM") ? 2 : anchor.contains("TOP") ? 0 : 1;
        side = link.get("side").getAsString();
        configuredAlignment = style("textAlignment");
        alignTo(axisX);
        spacing = style("numberSpacing");
        String style = style("textStyle");
        outline = style.equals("OUTLINE");
        shadow = !outline && (overrides.has("textShadows") ? overrides.get("textShadows").getAsBoolean()
                : !settings.renderer.has("textShadows") || settings.renderer.get("textShadows").getAsBoolean());
        padding = HudLayout.clamp(id.equals("keystrokes") ? settings.renderer.get("elementPadding").getAsInt()
                : number("padding", "elementPadding"), 0, 16);
        colour = 0xff000000 | number("textColour", "textColour");
        background = style.equals("BACKDROP") ? HudLayout.backdropAlpha(number("backdropOpacity", "backdropOpacity")) << 24 : 0;
        scale = options.has("scalePercent") ? HudLayout.clamp(value("scalePercent"), 50, 300) / 100f : 1f;
        int room = (int) ((screenWidth - settings.margin() * 2 - 4 * padding) / scale) + 1;
        int limit = number("maxWidth", "maxElementWidth");
        maxWidth = Math.max(1, limit > 0 ? Math.min(room, limit) : room);
        count = rowWidth = rowHeight = ownWidth = width = height = iconSize = iconGap = slotWidth = 0;
        positioned = false;
        parent = null;
    }

    private void alignTo(int axis) {
        alignment = configuredAlignment;
        if (alignment.equals("AUTOMATIC")) alignment = pairs ? "EDGES" : axis == 0 ? "LEFT" : axis == 2 ? "RIGHT" : "CENTER";
    }

    String prefix(String key, String name) {
        if (!showName(key)) return "";
        int gap = HudLayout.clamp(line(key, "gap", 0), 1, 50);
        if (gap == 1) return name + " ";
        StringBuilder result = new StringBuilder(name);
        for (int i = 0; i < gap; i++) result.append(' ');
        return result.toString();
    }

    void text(String text) { pair("", "", text, "", 0); }

    void pair(String key, String label, String value, String widest) {
        pair(key, label, value, widest, 3);
    }

    void pair(String key, String label, String value, String widest, int leastGap) {
        if (rows.size() == count) rows.add(new Row());
        Row row = rows.get(count++);
        row.label = showName(key) ? label : "";
        row.value = value;
        row.widest = spacing.equals("OFF") ? "" : widest;
        row.widestLabel = "";
        row.gap = HudLayout.clamp(line(key, "gap", 0), 0, 50);
        row.leastGap = leastGap;
        row.colour = colour;
        row.icon = null;
        row.effect = -1;
        row.duration = null;
        row.arrow = 0;
        row.bar = -1;
    }

    Row last() { return rows.get(count - 1); }

    void wrap(HudCanvas canvas, String text) {
        wrap(canvas, text, "");
    }

    void wrap(HudCanvas canvas, String text, String style) {
        int limit = Math.max(1, maxWidth - iconSize - iconGap);
        while (!text.isEmpty()) {
            String line = text.startsWith("§") ? text : style + text;
            if (canvas.width(line) <= limit) {
                text(line);
                return;
            }
            int end = 0, space = -1, comma = -1;
            while (end < line.length()) {
                if (line.charAt(end) == '§' && end + 1 < line.length()) {
                    end += 2;
                    continue;
                }
                if (line.charAt(end) == ' ') space = end;
                // Omit only an enchantment list separator at a wrap, never punctuation in an item name.
                if (line.charAt(end) == ',' && line.startsWith("§r, §7", end - 2)) comma = end;
                if (canvas.width(line.substring(0, end + 1)) > limit) break;
                end++;
            }
            if (comma > 0) end = comma;
            else if (space > 0) end = space;
            else if (end < line.length() && canvas.width(line.substring(0, end)) == 0) end++;
            text(line.substring(0, end));
            text = line.substring(end == comma ? end + 1 : end).trim();
        }
    }

    /** Durability numbers sit above hotbar-sized icons unless names or limited room require a list. */
    void measureGear(HudCanvas c, int screenWidth) {
        if (count == 0 || on("showItemNames")) return;
        int stride = 20;
        float factor = numberScale();
        for (int i = 0; i < count; i++) {
            Row row = rows.get(i);
            int widest = Math.max(c.width(row.value), c.width(row.widest));
            stride = Math.max(stride, (int) Math.ceil((widest - 1) * factor) + 2);
        }
        int available = besideHotbar() ? screenWidth / 2 - 112 - settings.margin() : maxWidth;
        int content = count * stride - 4;
        if (content > available) return;
        slotWidth = stride;
        iconY = string("durabilityFormat").equals("NONE") ? 0 : (int) Math.ceil(9 * factor) + 2;
        box(content + padding * 4, iconY + 16 + padding * 4);
    }

    void measure(HudCanvas c) {
        if (count == 0) return;
        for (int i = 0; i < count; i++) {
            Row row = rows.get(i);
            row.lw = c.width(row.label);
            row.vw = plainLabels ? c.plainWidth(row.value) : c.width(row.value);
            int gap = row.gap > 0 || !edges() ? row.gap : row.leastGap;
            int extra = row.lw == 0 ? 0 : c.width(" ") * Math.max(0, gap - 1);
            int name = spacing.equals("OFF") ? row.lw : Math.max(row.lw, c.width(row.widestLabel));
            rowWidth = Math.max(rowWidth, name + extra + Math.max(row.vw, c.width(row.widest)));
            if (row.duration != null) {
                row.durationWidth = c.width(row.duration);
                rowWidth = Math.max(rowWidth, row.durationWidth);
            }
        }
        rowHeight = Math.max(9, iconSize) + padding;
        arrowRoom = id.equals("subtitles") ? c.width(">") + c.width(" ") : 0;
        int w = Math.min(maxWidth, rowWidth + iconSize + iconGap + 2 * arrowRoom);
        if (id.equals("itemLog")) {
            // The item rows scale as one unit inside the unscaled panel padding.
            ownWidth = width = (int) Math.ceil((w - 1) * scale) + 4 * padding;
            height = (int) Math.ceil((count * rowHeight - padding) * scale) + 4 * padding;
            return;
        }
        int h = iconSize == 0 ? HudLayout.textHeight(count, padding) : count * rowHeight + padding * 3;
        if (id.equals("statusEffect") && iconSize > 0) h -= padding == 0 ? 1 : 2;
        box(HudLayout.textWidth(w, padding), h);
    }

    /** Keep at least a heading, an entry and the omitted count when a stack runs out of room. */
    boolean shorten(HudCanvas c, int overflow) {
        if (count <= 3 || !(id.equals("food") || id.equals("projectile") || id.equals("entity"))) return false;
        int keep = Math.max(3, count - (overflow + rowHeight - 1) / rowHeight);
        int hidden = count - keep + 1;
        count = keep - 1;
        text("+" + hidden + " more");
        rowWidth = 0;
        measure(c);
        return true;
    }

    void box(int w, int h) {
        ownWidth = width = (int) Math.ceil(w * scale);
        height = (int) Math.ceil(h * scale);
    }

    String filled(String value, String widest) {
        return filled(value, widest.length());
    }

    String filled(String value, int length) {
        if (!spacing.equals("FILL") || value.length() >= length || !NUMBER.matcher(value).matches()) return value;
        int sign = value.charAt(0) == '-' || value.charAt(0) == '+' ? 1 : 0;
        StringBuilder result = new StringBuilder(length);
        if (sign != 0) result.append(value.charAt(0));
        for (int i = value.length(); i < length; i++) result.append('0');
        return result.append(value, sign, value.length()).toString();
    }

    void resolve(Map<String, Panel> names) {
        positioned = false;
        width = ownWidth;
        parent = null;
        if (!visible() || side.equals("NONE")) return;
        Panel next = this;
        for (int i = 0; i < names.size(); i++) {
            if (next.side.equals("NONE")) return;
            next = names.get(next.link.get("element").getAsString());
            if (next == null || next == this) return;
            if (next.visible()) {
                // Ignore the edge that would close a cycle in a hand-edited config.
                for (Panel p = next; p != null; p = p.parent) if (p == this) return;
                parent = next;
                return;
            }
        }
    }

    Panel column() {
        Panel p = this;
        while (p.parent != null && (p.side.equals("ABOVE") || p.side.equals("BELOW"))) p = p.parent;
        return p;
    }

    boolean ownSize() {
        return id.equals("itemLog") || id.equals("keystrokes") || id.equals("dateTime") || id.equals("subtitles");
    }

    void place(int screenWidth, int screenHeight) {
        if (positioned || !visible()) return;
        if (parent != null) {
            parent.place(screenWidth, screenHeight);
            alignTo(parent.axisX);
            int gap = id.equals("subtitles") ? settings.margin() : 0;
            left = HudLayout.linkedX(side, parent.axisX, parent.left, parent.width, width, gap);
            top = HudLayout.linkedY(side, 0, parent.top, parent.height, height, 0);
        } else {
            // Limit the displacement before adding it: a hand-edited offset can
            // overflow both the anchor sum and the far edge of the panel.
            int dx = HudLayout.clamp((int) core.get("x").getAsDouble(), -screenWidth, screenWidth);
            int dy = HudLayout.clamp((int) core.get("y").getAsDouble(), -screenHeight, screenHeight);
            left = HudLayout.align(axisX, screenWidth, width) + dx;
            top = HudLayout.align(axisY, screenHeight, height) + dy;
            if (axisX == 1 && axisY == 1 && (id.equals("reach") || id.equals("fishing"))) {
                top = (screenHeight - 15) / 2 + 12 + settings.margin() + dy;
            }
            int hotbarLeft = screenWidth / 2 + 112;
            if (besideHotbar() && slotWidth == 0) {
                int candidate = hotbarLeft + settings.margin();
                if (candidate + width <= screenWidth - settings.margin()) left = candidate;
                else if (screenWidth / 2 >= 112 + width - HudLayout.inset(padding)) left = hotbarLeft;
                else if (settings.renderer.get("avoidVanillaHud").getAsBoolean()) {
                    top = Math.min(top, screenHeight - 49 - height);
                }
            } else if (besideHotbar() && screenWidth / 2 >= 112 + width - HudLayout.inset(padding)) {
                left = hotbarLeft - HudLayout.inset(padding);
            } else if (settings.renderer.get("avoidVanillaHud").getAsBoolean() && axisX == 1 && axisY == 2) {
                top = Math.min(top, screenHeight - 49 - height);
            }
        }
        if (left < 0 || left + width > screenWidth) left = constrain(left, screenWidth, width);
        if ((parent == null || column() == this) && (top < 0 || top + height > screenHeight)) {
            top = constrain(top, screenHeight, height);
        }
        positioned = true;
    }

    int constrain(int position, int screen, int size) {
        int margin = HudLayout.clamp((screen - size) / 2, 0, settings.margin());
        return HudLayout.clamp(position, margin, screen - size - margin);
    }

    private static void item(HudCanvas c, Row row, int x, int y) {
        if (row.icon != null) c.item(row.icon, x, y);
        if (row.effect >= 0) c.effectIcon(row.effect, x, y);
        if (row.bar >= 0) {
            c.fill(x + 2, y + 13, 13, 2, 0xff000000);
            c.fill(x + 2, y + 13, row.bar, 1, row.barColour);
        }
    }

    void drawRows(HudCanvas c) {
        int inset = HudLayout.inset(padding);
        if (slotWidth > 0) {
            float factor = numberScale();
            int y = inset + (besideHotbar() ? 1 : 0);
            for (int i = 0; i < count; i++) {
                Row row = rows.get(i);
                int x = inset + slotWidth * i;
                item(c, row, x, y + iconY);
                if (!row.value.isEmpty()) {
                    c.push(x + Math.round((16 - (c.width(row.value) - 1) * factor) / 2), y, factor);
                    drawText(c, row.value, 0, 0, row.colour);
                    c.pop();
                }
            }
            return;
        }
        boolean log = id.equals("itemLog");
        boolean effects = id.equals("statusEffect") && iconSize > 0;
        int innerWidth = log ? (int) ((width - inset * 2) / scale) : width - inset * 2;
        if (log) inset = 0;
        int x = inset + iconSize + iconGap + arrowRoom;
        int room = Math.max(1, innerWidth + 1 - iconSize - iconGap - 2 * arrowRoom);
        int axis = alignment.equals("CENTER") ? 1 : alignment.equals("RIGHT") ? 2 : 0;
        for (int i = 0; i < count; i++) {
            Row row = rows.get(i);
            int y = (effects ? Math.max(1, inset) : inset) + rowHeight * i;
            int gap = row.lw == 0 ? 0 : c.width(" ") * Math.max(0, row.gap - 1);
            int line = row.lw + row.vw + gap;
            int start = x + HudLayout.align(axis, room, Math.min(room, line));
            if (iconSize != 0) item(c, row, log ? start - iconSize - iconGap : inset, effects ? y - 1 : y);
            if (row.arrow < 0) drawText(c, "<", inset, y, row.colour);
            if (row.arrow > 0) drawText(c, ">", inset + innerWidth + 1 - c.width(">"), y, row.colour);
            if (row.duration != null) {
                int timeX = x + HudLayout.align(axis, room, Math.min(room, row.durationWidth));
                if (row.durationWidth > room) {
                    c.push(timeX, y + 9, room / (float) row.durationWidth);
                    drawText(c, row.duration, 0, 0, row.colour);
                    c.pop();
                } else {
                    drawText(c, row.duration, timeX, y + 9, row.colour);
                }
            } else {
                // Armour item names sit one pixel lower than the icon centre, as in ArmourInfoHud.
                y += id.equals("armourInfo") ? 5 : Math.max(0, (iconSize - 7) / 2);
            }
            boolean shrink = line > room && room > 0;
            if (shrink) {
                c.push(start, y, room / (float) line);
                start = y = 0;
            }
            if (row.lw != 0) drawText(c, row.label, start, y, row.colour);
            int offset = !shrink && edges() && row.lw > 0 && row.gap == 0 ? room - row.vw : row.lw + gap;
            drawText(c, row.value, start + offset, y, row.colour);
            if (shrink) c.pop();
        }
    }

    void drawText(HudCanvas c, String text, int x, int y, int argb) {
        if (outline) {
            String plain = CODES.matcher(text).replaceAll("");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx != 0 || dy != 0) paint(c, plain, x + dx, y + dy, argb & 0xff000000, false);
                }
            }
        }
        paint(c, text, x, y, argb, shadow);
    }

    private void paint(HudCanvas c, String text, int x, int y, int argb, boolean shadows) {
        if (plainLabels) c.plainText(text, x, y, argb, shadows);
        else c.text(text, x, y, argb, shadows);
    }

    static final class Row {
        String label, value, widest, widestLabel, duration;
        int gap, leastGap, colour, lw, vw, effect, bar, barColour, durationWidth, arrow;
        Object icon;
    }
}
