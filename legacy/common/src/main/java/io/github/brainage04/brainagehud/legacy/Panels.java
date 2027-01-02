package io.github.brainage04.brainagehud.legacy;

import static io.github.brainage04.brainagehud.legacy.HudLayout.decimal;

import io.github.brainage04.brainagehud.shared.CaptureInputs;
import io.github.brainage04.brainagehud.shared.EnumMovementState;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Composes a tick snapshot into measured panels. Only key transitions update between ticks. */
final class Panels {
    private static final String[] IDS = {
        "position", "performance", "network", "statusEffect", "toggleSprint", "keystrokes", "dateTime", "itemLog",
        "projectile", "food", "entity", "motion", "subtitles", "reach", "fishing", "armourInfo", "enchantInfo"
    };
    private static final String[] GROUPS = {"Creatures", "Water Creatures", "Ambient", "Monsters", "Others"};
    private static final String[] PROJECTILES = {"Arrows", "Snowballs", "Eggs", "Ender Pearls"};
    final List<Panel> all = new ArrayList<>();
    private final Map<String, Panel> names = new LinkedHashMap<>();
    private final LegacyHud hud;
    private final HudFrame f;
    private final History history;
    private final Keys keys = new Keys();
    private final List<String> reach = new ArrayList<>(3);
    private boolean clickMode, editing;
    private int width, height;
    boolean dirty = true;

    Panels(LegacyHud hud) {
        this.hud = hud;
        f = hud.frame;
        history = hud.history;
        for (String id : IDS) {
            Panel p = new Panel(hud.settings, id);
            all.add(p);
            names.put(p.name, p);
        }
    }

    void disconnect() {
        reach.clear();
        clickMode = false;
        dirty = true;
    }

    void draw(HudCanvas canvas, int w, int h, boolean edit) {
        if (dirty || width != w || height != h || edit != editing) {
            width = w;
            height = h;
            editing = edit;
            for (Panel p : all) {
                p.begin(w);
                if (!p.enabled()) continue;
                if (f.world != null) populate(canvas, p);
                if (!p.visible()) p.measure(canvas);
                if (!p.visible() && edit) {
                    p.text(p.name);
                    p.measure(canvas);
                }
            }
            arrange(canvas);
            dirty = false;
        }
        for (Panel p : all) {
            if (!p.visible()) continue;
            if (p.background != 0) canvas.fill(p.left, p.top, p.width, p.height, p.background);
            int inset = p.id.equals("itemLog") ? HudLayout.inset(p.padding) : 0;
            canvas.push(p.left + inset, p.top + inset, p.scale);
            if (f.world != null && p.id.equals("keystrokes") && keys.rows > 0) keys.draw(canvas, p, f, history);
            else p.drawRows(canvas);
            canvas.pop();
        }
    }

    private void arrange(HudCanvas c) {
        // A change either drops a panel or removes rows, so a retry always has less to place.
        boolean retry;
        do {
            for (Panel p : all) p.parent = null;
            for (Panel p : all) p.resolve(names);
            for (Panel p : all) {
                if (!p.visible() || p.ownSize()) continue;
                Panel column = p.column();
                if (!column.ownSize()) column.width = Math.max(column.width, p.width);
            }
            for (Panel p : all) {
                if (!p.visible() || p.ownSize()) continue;
                p.width = Math.max(p.width, p.column().width);
            }
            for (Panel p : all) p.place(width, height);
            retry = false;
            if (!editing) {
                for (Panel p : all) {
                    if (p.visible() && p.column() == p && fit(c, p)) {
                        retry = true;
                        break;
                    }
                }
            }
        } while (retry);
    }

    private boolean fit(HudCanvas c, Panel root) {
        int limit = root.axisY == 2 ? hud.settings.margin() : height - hud.settings.margin();
        int offset = 0;
        for (Panel other : all) {
            if (!other.visible() || root == other.column() || other.left >= root.left + root.width
                    || root.left >= other.left + other.width) continue;
            if (root.axisY == 2 && other.axisY == 0) limit = Math.max(limit, other.top + other.height);
            if (root.axisY == 0 && other.axisY == 2) limit = Math.min(limit, other.top);
            if (root.axisY == 2 && other.id.equals("armourInfo")) {
                int gap = root.id.equals("subtitles") ? hud.settings.margin() : 0;
                offset = Math.min(offset, other.top - root.top - root.height - gap);
            }
        }
        int top = height, bottom = 0;
        for (Panel p : all) {
            if (!p.visible() || p.column() != root) continue;
            p.top += offset;
            top = Math.min(top, p.top);
            bottom = Math.max(bottom, p.top + p.height);
        }
        int overflow = root.axisY == 2 ? limit - top : bottom - limit;
        if (overflow <= 0) return false;
        Panel remove = null;
        for (Panel p : all) {
            if (!p.visible() || p.column() != root) continue;
            if (p.shorten(c, overflow)) return true;
            if (priority(p) > priority(remove)) remove = p;
        }
        if (remove == null) return false;
        remove.height = 0;
        return true;
    }

    private static int priority(Panel p) {
        if (p == null) return 0;
        switch (p.id) {
            case "itemLog": return 4;
            case "network": case "entity": return 3;
            case "performance": case "motion": return 2;
            case "food": case "reach": return 1;
            default: return 0;
        }
    }

    private void populate(HudCanvas canvas, Panel p) {
        switch (p.id) {
            case "position": position(p); break;
            case "performance": performance(p); break;
            case "network": network(p); break;
            case "toggleSprint": movement(p); break;
            case "dateTime":
                ZonedDateTime now = CaptureInputs.current == null ? ZonedDateTime.now() : CaptureInputs.current.now;
                if (p.on("showDate")) p.text(HudLayout.date(now));
                if (p.on("showTime")) p.text(HudLayout.time(now, p.on("twelveHourFormat")));
                if (p.on("showTimezone")) p.text(HudLayout.timezone(now));
                break;
            case "keystrokes": keys.measure(p); break;
            case "motion":
                if (p.on("showAxes")) {
                    speed(p, "Motion X", f.dx);
                    speed(p, "Motion Y", f.dy);
                    speed(p, "Motion Z", f.dz);
                }
                if (p.on("showHorizontalSpeed")) speed(p, "Speed", Math.hypot(f.dx, f.dz));
                break;
            case "entity":
                p.text("§lEntities:");
                int total = 0;
                for (String group : GROUPS) {
                    int amount = f.entities.getOrDefault(group, 0);
                    total += amount;
                    if (p.on("show" + group.replace(" ", ""))) count(p, group, amount, "");
                }
                count(p, "Total", total, "");
                break;
            case "food": case "projectile": inventory(p); break;
            case "reach": reach(p); break;
            case "fishing": for (String text : f.fishing) p.wrap(canvas, text); break;
            case "armourInfo":
                armour(p);
                p.measureGear(canvas, width);
                break;
            case "enchantInfo": enchants(canvas, p); break;
            case "statusEffect": effects(p); break;
            case "itemLog":
                p.iconSize = 16;
                p.iconGap = 4;
                int widestDelta = 0;
                for (History.Change change : history.changes) {
                    widestDelta = Math.max(widestDelta, delta(change.delta).length());
                }
                for (History.Change change : history.changes) {
                    String value = p.filled(delta(change.delta), widestDelta);
                    p.text((change.delta > 0 ? "§a" : "§c") + value + "x §r" + change.name);
                    p.last().icon = change.stack;
                    p.last().colour = (history.alpha(change, p.value("fadeSeconds")) << 24) | (p.colour & 0xffffff);
                }
                break;
            case "subtitles":
                long nowNanos = System.nanoTime();
                for (Map.Entry<String, History.Sound> e : history.sounds.entrySet()) {
                    History.Sound sound = e.getValue();
                    if (!sound.inRange(f)) continue;
                    p.text(e.getKey());
                    p.last().arrow = sound.side(f);
                    p.last().colour = sound.fade(p.colour, nowNanos);
                }
                break;
            default: throw new IllegalStateException(p.id);
        }
    }

    private void effects(Panel p) {
        boolean icons = p.on("showIcons"), timers = p.on("showDurations");
        if (icons) {
            p.iconSize = 18;
            p.iconGap = 4;
        }
        CaptureInputs capture = CaptureInputs.current;
        for (HudFrame.Effect effect : f.effects) {
            String time = timers ? HudLayout.duration(capture == null ? effect.ticks : capture.effectTicks) : null;
            if (icons) {
                p.text(effect.name);
                p.last().effect = effect.textureIndex;
                p.last().duration = time;
            } else if (timers) {
                p.pair("effects", effect.name + ": ", time, "9:59:59", 1);
            } else {
                p.text(effect.name);
            }
        }
    }

    private void movement(Panel p) {
        if (p.on("showInternalValues")) {
            internal(p, "Sprint toggle: ", hud.sprintToggled());
            internal(p, "Sprint key: ", f.sprintKey);
            internal(p, "Sneak toggle: ", hud.sneakToggled());
            internal(p, "Sneak key: ", f.sneakKey);
        }
        EnumMovementState state = hud.movement();
        p.text(state.label());
        if (state.muted()) p.last().colour = 0xffaaaaaa;
    }

    private static void internal(Panel p, String name, boolean value) {
        p.pair("internalValues", name, Boolean.toString(value), "false");
        p.last().colour = 0xffaaaaaa;
    }

    private static void axis(Panel p, String label, double pos) {
        int places = p.value("positionDecimalPlaces");
        String widest = decimal(-99999, places);
        String chunk = p.on("showChunkPosition") ? " " + HudLayout.chunk(pos) : "";
        p.pair("position", label, p.filled(decimal(pos, places), widest) + chunk, widest + chunk, 1);
    }

    private static String delta(int delta) {
        return (delta > 0 ? "+" : "") + delta;
    }

    private static void stats(Panel p, String key, String text) {
        if (text.isEmpty()) return;
        String counts = text.substring(3);
        int slash = counts.indexOf('/');
        String value = p.filled(counts.substring(0, slash), "9999") + "/"
                + p.filled(counts.substring(slash + 1), "9999");
        p.pair(key, text.substring(0, 3), value, "9999/9999", 1);
    }

    private void position(Panel p) {
        if (p.on("showPosition")) {
            axis(p, "X: ", f.x);
            axis(p, "Y: ", f.y);
            axis(p, "Z: ", f.z);
        }
        if (p.on("cCounter")) stats(p, "sections", HudLayout.sectionCount(f.sectionStats));
        if (p.on("eCounter")) stats(p, "entities", HudLayout.entityCount(f.entityStats));
        if (p.on("showDirection")) {
            float yaw = f.yaw % 360f;
            if (yaw >= 180f) yaw -= 360f;
            if (yaw < -180f) yaw += 360f;
            String direction = HudLayout.yawLabel(yaw);
            int split = direction.indexOf('(');
            String prefix = p.prefix("facing", "Facing:");
            p.pair("facingPair", prefix + direction.substring(0, split), direction.substring(split), "(-X, -Z)");
            p.last().widestLabel = prefix + "NW ";
            if (p.on("showRotation") && (!p.on("rotationOnlyWithFarmingTool") || f.farmingTool)) {
                int places = p.value("rotationDecimalPlaces");
                String left = p.filled(decimal(yaw, places), decimal(-180, places));
                if (p.on("showTrueYaw") && f.yaw != yaw) {
                    left += " [" + p.filled(decimal(f.yaw, places), decimal(-9999, places)) + "]";
                }
                String pitch = decimal(-90, places);
                String rotation = p.prefix("rotation", "Rotation:");
                String end = p.edges() ? " " : " / ";
                p.pair("rotationPair", rotation + left + end, p.filled(decimal(f.pitch, places), pitch), pitch);
                p.last().widestLabel = rotation + decimal(-180, places)
                        + (p.on("showTrueYaw") ? " [" + decimal(-9999, places) + "]" : "") + end;
            }
        }
        if (p.on("showLight")) {
            String prefix = p.prefix("light", "Light:");
            String end = p.edges() ? " sky " : " sky, ";
            p.pair("lightPair", prefix + p.filled(Integer.toString(f.skyLight), "15") + end,
                    p.filled(Integer.toString(f.blockLight), "15") + " block", "15 block", 1);
            p.last().widestLabel = prefix + "15" + end;
        }
        if (p.on("showBiome") && f.biome != null) p.pair("biome", "Biome: ", f.biome, "");
    }

    private void performance(Panel p) {
        CaptureInputs capture = CaptureInputs.current;
        if (p.on("showFps")) {
            int fps = capture == null ? f.fps : capture.fps;
            p.pair("fps", "FPS: ", p.filled(Integer.toString(fps), "9999"), "9999");
        }
        if (p.on("showRamUsage")) {
            Runtime vm = Runtime.getRuntime();
            long max = capture == null ? vm.maxMemory() : capture.maxBytes;
            long used = capture == null ? vm.totalMemory() - vm.freeMemory() : capture.usedBytes;
            long maxMb = max >> 20;
            String end = "/" + maxMb + "MB)";
            String percent = p.filled(Long.toString(used * 100 / max), "100");
            String mebibytes = p.filled(Long.toString(used >> 20), Long.toString(maxMb));
            p.pair("ram", "RAM: ", percent + "% (" + mebibytes + end, "100% (" + maxMb + end);
        }
        if (p.on("showGpuUsage")) {
            double usage = capture == null ? f.gpuUsage : capture.gpuPercent;
            String value = usage < 0 ? "-" : p.filled(Long.toString(Math.round(usage)), "100") + "%";
            p.pair("gpu", "GPU: ", value, "100%");
        }
        if (p.on("showGpuFrameTime")) {
            double millis = capture == null ? f.gpuFrameTime : capture.gpuMillis;
            String value = millis < 0 ? "-" : p.filled(decimal(millis, 1), decimal(999, 1)) + " ms";
            p.pair("gpuTime", "GPU Time: ", value, decimal(999, 1) + " ms");
        }
        if (p.on("showCpuUsage")) {
            long percent = capture == null ? cpuPercent() : capture.cpuPercent;
            p.pair("cpu", "CPU: ", percent < 0 ? "-" : p.filled(Long.toString(percent), "100") + "%", "100%");
        }
    }

    private static long cpuPercent() {
        java.lang.management.OperatingSystemMXBean bean = java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        if (!(bean instanceof com.sun.management.OperatingSystemMXBean)) return -1;
        double load = ((com.sun.management.OperatingSystemMXBean) bean).getProcessCpuLoad();
        return load < 0 ? -1 : Math.round(load * 100);
    }

    private void network(Panel p) {
        CaptureInputs capture = CaptureInputs.current;
        boolean colours = p.on("colourValues");
        if (p.on("showPing")) {
            int ping = capture == null ? history.ping : capture.ping;
            String code = ping < 50 ? "§2" : ping < 100 ? "§a" : ping < 200 ? "§e" : ping < 300 ? "§c" : "§4";
            String value = ping < 0 ? "-" : (colours ? code : "") + p.filled(Integer.toString(ping), "9999") + "ms";
            p.pair("ping", "Ping: ", value, "9999ms");
        }
        if (p.on("showTps")) {
            double tps = capture == null ? history.tps : capture.tps;
            int places = p.value("tpsDecimalPlaces");
            String code = tps > 19 ? "§2" : tps > 18 ? "§a" : tps > 15 ? "§6" : tps > 10 ? "§c" : "§4";
            String widest = decimal(20, places);
            p.pair("tps", "TPS: ", tps < 0 ? "-" : (colours ? code : "") + p.filled(decimal(tps, places), widest), widest);
        }
    }

    private static void speed(Panel p, String label, double speed) {
        int places = p.value("decimalPlaces");
        boolean ticks = p.on("showBlocksPerTick");
        String blocks = decimal(-99, places);
        String suffix = ticks ? " (" + p.filled(decimal(speed, places), blocks) + " m/tick)" : "";
        String widestSuffix = ticks ? " (" + blocks + " m/tick)" : "";
        String widest = decimal(-999, places);
        p.pair(label.equals("Speed") ? "speed" : "axes", label + ": ", p.filled(decimal(20 * speed, places), widest)
                + " m/s" + suffix, widest + " m/s" + widestSuffix);
    }

    private static void count(Panel p, String name, int amount, String slots) {
        p.pair("counts", name + ": ", p.filled(Integer.toString(amount), "999") + slots, "999" + slots);
    }

    private void inventory(Panel p) {
        boolean food = p.id.equals("food"), empty = true;
        String header = food ? "§lFood:" : "§lProjectiles:";
        if (food) {
            for (Map.Entry<String, HudFrame.Count> e : f.inventory.entrySet()) {
                HudFrame.Count item = e.getValue();
                if (!item.food) continue;
                if (empty) p.text(header);
                empty = false;
                count(p, e.getKey(), item.total, p.on("showSlotCounts") && item.slots.size() > 1 ? " " + item.slots : "");
            }
        } else {
            for (String type : PROJECTILES) {
                if (!p.on("show" + type.replace(" ", ""))) continue;
                int total = 0;
                List<Integer> slots = p.on("showSlotCounts") ? new ArrayList<>() : null;
                for (HudFrame.Count item : f.inventory.values()) {
                    if (!type.equals(item.projectile)) continue;
                    total += item.total;
                    if (slots != null) slots.addAll(item.slots);
                }
                if (total == 0) continue;
                if (empty) p.text(header);
                empty = false;
                count(p, type, total, slots != null && slots.size() > 1 ? " " + slots : "");
            }
        }
        if (empty) p.text(header + "§r§c N/A");
    }

    private void reach(Panel p) {
        boolean clicks = p.on("updateOnAttackClick");
        if (!clicks || !clickMode || history.attackPressed) {
            reach.clear();
            if (f.target != null) {
                if (p.on("showName")) reach.add(f.target);
                if (p.on("showCoordinates")) reach.add(f.targetX + ", " + f.targetY + ", " + f.targetZ);
                reach.add(decimal(f.distance, p.value("decimalPlaces")) + " blocks");
            }
        }
        clickMode = clicks;
        for (String line : reach) p.text(line);
    }

    private void armour(Panel p) {
        p.iconSize = 16;
        p.iconGap = HudLayout.inset(p.padding);
        String format = p.string("durabilityFormat");
        boolean showNames = p.on("showItemNames");
        for (HudFrame.Equipment slot : f.equipment) {
            if (!p.on(slot.mainHand ? "showMainHand" : "showArmour")) continue;
            int remaining = slot.maxDamage - slot.damage;
            String value = "", widest = "";
            if (slot.maxDamage > 0) {
                String max = Integer.toString(slot.maxDamage);
                switch (format) {
                    case "PERCENTAGE":
                        int places = p.value("durabilityDecimalPlaces");
                        widest = decimal(100, places) + "%";
                        value = p.filled(decimal(100d * remaining / slot.maxDamage, places), decimal(100, places)) + "%";
                        break;
                    case "BOTH_NUMBERS":
                        widest = max + " / " + max;
                        value = p.filled(Integer.toString(remaining), max) + " / " + max;
                        break;
                    case "FIRST_NUMBER":
                        widest = max;
                        value = p.filled(Integer.toString(remaining), max);
                        break;
                    default: break;
                }
            }
            boolean hasDurability = slot.maxDamage > 0 && !format.equals("NONE");
            String label = showNames ? slot.name + (hasDurability ? ": " : "") : "";
            p.pair("items", label, value, widest);
            p.last().icon = slot.stack;
            if (p.on("showDurabilityBar") && slot.damage > 0 && slot.maxDamage > 0) {
                float fraction = (float) remaining / slot.maxDamage;
                p.last().bar = Math.round(13 * fraction);
                p.last().barColour = java.awt.Color.HSBtoRGB(fraction / 3f, 1f, 1f);
            }
        }
    }

    private void enchants(HudCanvas c, Panel p) {
        if (f.available.isEmpty()) return;
        if (p.on("showItemName") && f.heldName != null) p.wrap(c, f.heldName, "§l");
        boolean compact = p.on("compactMode");
        for (int group = 0; group < 2; group++) {
            boolean missing = group == 1;
            if (!p.on(missing ? "showMissingEnchantments" : "showEnchantments")) continue;
            StringJoiner list = new StringJoiner("§r, §7");
            boolean header = missing && p.on("showMissingHeader");
            for (Map.Entry<String, Integer> e : f.available.entrySet()) {
                String id = e.getKey();
                Integer level = f.enchants.get(id);
                if ((level == null) != missing || missing && hud.blacklisted(id)) continue;
                String name = f.enchantNames.get(id);
                int max = e.getValue();
                if (!missing && (max > 1 || level != 1)) name += " " + HudLayout.level(level);
                if (!compact && missing && max > 1) name += " " + HudLayout.level(max);
                if (!compact && !missing && p.on("showMaxLevels") && level < max) name += " (max " + max + ")";
                if (compact) list.add(name);
                else {
                    if (header) p.text("§lMissing:");
                    header = false;
                    p.wrap(c, name, "§7");
                }
            }
            if (compact && list.length() > 0) p.wrap(c, (header ? "§lMissing: §r" : "") + "§7" + list, "§7");
        }
    }
}
