package io.github.brainage04.brainagehud.legacy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.util.Map;

/** Converts the legacy MoulConfig layout once. No writes go to the old mod's directory. */
final class Migration {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_RIGHT", "BOTTOM_LEFT", "BOTTOM_RIGHT", "LEFT", "RIGHT", "TOP", "BOTTOM", "CENTER"
    };
    private static final int[] PRIMARY = {
        0xaa0000, 0xff5555, 0xffaa00, 0xffff55, 0x00aa00, 0x55ff55, 0x55ffff, 0x00aaaa,
        0x0000aa, 0x5555ff, 0xff55ff, 0xaa00aa, 0xffffff, 0xaaaaaa, 0x555555, 0
    };

    private Migration() {}

    static void importSettings(JsonObject old, Settings settings) {
        if (old.has("lastVersion")) {
            Integer version = integer(old.get("lastVersion"));
            if (version == null || version < 0 || version > 5) {
                throw new IllegalArgumentException("Unknown ToggleSprint settings version");
            }
        }
        JsonObject control = child(old, "toggleMovementKeys");
        for (String key : new String[] {"Sprint", "Sneak"}) {
            JsonObject toggle = child(control, "toggle" + key);
            copy(toggle, "isEnabled", settings.options, "enableToggle" + key);
            copy(toggle, "defaultState", settings.options, key.equals("Sprint") ? "sprintOnStartup" : "sneakOnStartup");
        }
        JsonObject global = child(old, "globalGuiSettings");
        JsonObject renderer = settings.renderer;
        copy(global, "paddingInPixels", renderer, "elementPadding");
        copy(global, "maxElementWidth", renderer, "maxElementWidth");
        copy(global, "screenMargin", renderer, "screenMargin");
        Integer textColour = colour(global.get("textColour"));
        if (textColour != null) {
            renderer.addProperty("textColour", textColour);
        } else {
            Integer index = integer(global.get("primaryColour"));
            if (index != null && index >= 0 && index < PRIMARY.length) {
                renderer.addProperty("textColour", PRIMARY[index]);
            }
        }
        Integer backdropOpacity = percent(global.get("backdropOpacity"));
        if (backdropOpacity != null) renderer.addProperty("backdropOpacity", backdropOpacity);
        copy(global, "textShadows", renderer, "textShadows");

        JsonObject panels = child(old, "guiElements");
        panel(panels, "toggleSprintElement", settings.panel("toggleSprint"));
        panel(panels, "positionTracker", settings.panel("position"));
        panel(panels, "motionTracker", settings.panel("motion"));
        panel(panels, "realTimeTracker", settings.panel("dateTime"));
        panel(panels, "networkTracker", settings.panel("network"));
        panel(panels, "entityTracker", settings.panel("entity"));
        JsonObject rotation = child(panels, "rotationTracker"), position = settings.panel("position");
        JsonObject visibility = child(rotation, "coreSettings");
        copy(visibility, "isEnabled", position, "showRotation");
        copy(rotation, "decimals", position, "rotationDecimalPlaces");
        copy(rotation, "showTrueYaw", position, "showTrueYaw");
        copy(rotation, "dependOnFarmingTool", position, "rotationOnlyWithFarmingTool");
        JsonObject coordinates = child(panels, "positionTracker");
        Boolean showFacing = bool(coordinates.get("showFacing"));
        if (showFacing != null) {
            position.addProperty("showDirection", showFacing || Boolean.TRUE.equals(bool(visibility.get("isEnabled"))));
        }
        if (panels.has("pingTracker") || panels.has("tpsTracker")) {
            JsonObject network = settings.panel("network");
            panel(panels, "pingTracker", network);
            JsonObject ping = child(panels, "pingTracker"), tps = child(panels, "tpsTracker");
            boolean showPing = shown(ping), showTps = shown(tps);
            network.addProperty("showPing", showPing || !showTps);
            network.addProperty("showTps", showTps || !showPing);
            network.getAsJsonObject("coreSettings").addProperty("enabled", showPing || showTps);
            copy(ping, "showColor", network, "colourValues");
            copy(tps, "intervalsTracked", network, "tpsIntervalsTracked");
        }
        JsonObject inventory = child(old, "inventoryTrackers");
        panel(inventory, "equipmentTracker", settings.panel("armourInfo"));
        panel(inventory, "foodTracker", settings.panel("food"));
        panel(inventory, "projectileTracker", settings.panel("projectile"));
        JsonObject parity = child(old, "brainageHudParity");
        for (String key : new String[] {"performance", "keystrokes", "reach", "fishing"}) {
            panel(parity, key, settings.panel(key));
        }
        panel(parity, "statusEffectHud", settings.panel("statusEffect"));
        panel(parity, "enchantInfoHud", settings.panel("enchantInfo"));
        JsonObject markers = child(parity, "waypoints");
        copyMatching(markers, settings.options);
        Integer worldCentreColour = colour(markers.get("worldCentreColour"));
        if (worldCentreColour != null) settings.options.addProperty("worldCentreColour", worldCentreColour);
        copyMatching(child(parity, "enchantInfo"), settings.options);
        if (parity.has("fullbright")) {
            JsonElement light = parity.get("fullbright");
            if (light != null && light.isJsonPrimitive()) {
                JsonPrimitive value = light.getAsJsonPrimitive();
                if (value.isBoolean()) {
                    settings.options.addProperty("fullbright", value.getAsBoolean() ? 1f : 0f);
                } else if (value.isNumber()) {
                    try {
                        float amount = value.getAsFloat();
                        if (Float.isNaN(amount)) amount = 0f;
                        settings.options.addProperty(
                                "fullbright", Math.max(-1f, Math.min(1f, amount)));
                    } catch (NumberFormatException invalid) {
                        // An unreadable number inherits the default.
                    }
                }
            }
        }
    }

    private static void panel(JsonObject group, String key, JsonObject target) {
        JsonObject panel = child(group, key);
        copyMatching(panel, target);
        copy(panel, "includeArrays", target, "showSlotCounts");
        copy(panel, "includeDate", target, "showDate");
        copy(panel, "includeTimezone", target, "showTimezone");
        copy(panel, "showChunkCoordinates", target, "showChunkPosition");
        copy(panel, "showChunkCounter", target, "cCounter");
        copy(panel, "showEntityCounter", target, "eCounter");
        copy(panel, "showLightLevels", target, "showLight");
        copy(panel, "showAmbients", target, "showAmbient");
        copy(panel, "showTrueMotion", target, "showBlocksPerTick");
        copy(panel, "displayDurabilityBar", target, "showDurabilityBar");
        copy(panel, "decimals", target, key.equals("positionTracker") ? "positionDecimalPlaces"
                : key.equals("equipmentTracker") ? "durabilityDecimalPlaces" : "decimalPlaces");
        Integer time = integer(panel.get("timeFormat"));
        if (time != null && target.has("showTime") && target.has("twelveHourFormat")) {
            target.addProperty("showTime", time != 2);
            target.addProperty("twelveHourFormat", time != 1);
        }
        JsonElement itemTypes = panel.get("itemTypes");
        if (key.equals("projectileTracker") && itemTypes != null && itemTypes.isJsonArray()) {
            String[] options = {"showArrows", "showSnowballs", "showEggs", "showEnderPearls"};
            for (String option : options) target.addProperty(option, false);
            for (JsonElement type : itemTypes.getAsJsonArray()) {
                Integer i = integer(type);
                if (i != null && i >= 0 && i < options.length) target.addProperty(options[i], true);
            }
        }
        Integer clicks = integer(panel.get("clicksPerSecondFormat"));
        if (clicks != null && target.has("clicksPerSecondFormat")) {
            String[] modes = {"NONE", "LEFT_CLICK", "RIGHT_CLICK", "BOTH"};
            target.addProperty("clicksPerSecondFormat", modes[HudLayout.clamp(clicks, 0, 3)]);
        } else if (key.equals("keystrokes") && panel.has("showCps")) {
            Boolean showCps = bool(panel.get("showCps"));
            if (showCps != null) {
                target.addProperty("clicksPerSecondFormat", showCps ? "BOTH" : "NONE");
            }
        }
        Integer keyBackdropOpacity = percent(panel.get("keyBackdropOpacity"));
        if (keyBackdropOpacity != null && target.has("keyBackdropOpacity")) {
            target.addProperty("keyBackdropOpacity", keyBackdropOpacity);
        }
        Integer prefixFormat = integer(panel.get("prefixFormat"));
        if (key.equals("equipmentTracker") && prefixFormat != null) {
            target.addProperty("showItemNames", prefixFormat == 1);
        }
        Integer durabilityFormat = integer(panel.get("durabilityFormat"));
        if (durabilityFormat != null && target.has("durabilityFormat")) {
            String[] modes = {"PERCENTAGE", "BOTH_NUMBERS", "FIRST_NUMBER"};
            target.addProperty("durabilityFormat", modes[HudLayout.clamp(durabilityFormat, 0, 2)]);
        }
        if (key.equals("equipmentTracker") && itemTypes != null && itemTypes.isJsonArray()) {
            boolean hand = false, armour = false;
            for (JsonElement id : itemTypes.getAsJsonArray()) {
                Integer value = integer(id);
                if (value == null) continue;
                if (value == 0) hand = true;
                else if (value >= 1 && value <= 4) armour = true;
            }
            target.addProperty("showMainHand", hand);
            target.addProperty("showArmour", armour);
        }
        JsonElement coreElement = panel.get("coreSettings");
        if (coreElement == null || !coreElement.isJsonObject()) return;
        JsonObject original = coreElement.getAsJsonObject();
        JsonObject core = target.getAsJsonObject("coreSettings");
        copy(original, "isEnabled", core, "enabled");
        Integer anchorCorner = integer(original.get("anchorCorner"));
        if (anchorCorner != null) {
            String anchor = ANCHORS[HudLayout.clamp(anchorCorner, 0, 8)];
            core.addProperty("elementAnchor", anchor);
            for (String axis : new String[] {"x", "y"}) {
                JsonElement offsetElement = original.get(axis);
                if (!isNumber(offsetElement)) continue;
                double offset;
                try {
                    offset = offsetElement.getAsDouble();
                } catch (NumberFormatException invalid) {
                    continue;
                }
                boolean x = axis.equals("x");
                if (anchor.contains(x ? "RIGHT" : "BOTTOM")) offset = -offset;
                else if (!anchor.contains(x ? "LEFT" : "TOP")) offset = -offset / 2;
                core.addProperty(axis, (int) Math.floor(offset));
            }
            // Old offsets were absolute distances from an anchor, not linked to another element.
            core.getAsJsonObject("link").addProperty("side", "NONE");
            core.getAsJsonObject("link").addProperty("element", "");
        }
        JsonObject from = child(original, "elementOverrides"), to = core.getAsJsonObject("elementOverrides");
        for (String option : new String[] {"padding", "maxWidth", "textColour", "backdropOpacity"}) {
            String flag = "override" + Character.toUpperCase(option.charAt(0)) + option.substring(1);
            JsonObject override = to.getAsJsonObject(option);
            copy(from, flag, override, "enabled");
            if (!from.has(option)) continue;
            JsonElement value = from.get(option);
            if (option.equals("textColour")) {
                Integer colour = colour(value);
                if (colour != null) override.addProperty("value", colour);
            } else if (option.equals("backdropOpacity")) {
                Integer opacity = percent(value);
                if (opacity != null) override.addProperty("value", opacity);
            } else {
                Integer number = integer(value);
                if (number != null) override.addProperty("value", number);
            }
        }
        if (Boolean.TRUE.equals(bool(from.get("overrideTextShadows")))) {
            copy(from, "textShadows", to, "textShadows");
        }
    }

    private static boolean shown(JsonObject element) {
        JsonObject core = child(element, "coreSettings");
        return Boolean.TRUE.equals(bool(core.get("isEnabled")));
    }

    private static JsonObject child(JsonObject root, String key) {
        return root.has(key) && root.get(key).isJsonObject() ? root.getAsJsonObject(key) : new JsonObject();
    }

    private static void copyMatching(JsonObject from, JsonObject to) {
        for (Map.Entry<String, JsonElement> e : from.entrySet()) {
            JsonElement expected = to.get(e.getKey());
            if (expected != null && sameKind(expected, e.getValue())) to.add(e.getKey(), e.getValue());
        }
    }

    private static void copy(JsonObject from, String key, JsonObject to, String dest) {
        if (!from.has(key)) return;
        JsonElement value = from.get(key);
        if (value == null || !value.isJsonPrimitive()) return;
        JsonElement expected = to.get(dest);
        if (expected != null && !sameKind(expected, value)) return;
        to.add(dest, value);
    }

    private static boolean sameKind(JsonElement expected, JsonElement value) {
        if (expected == null || value == null || !expected.isJsonPrimitive() || !value.isJsonPrimitive()) {
            return false;
        }
        JsonPrimitive a = expected.getAsJsonPrimitive(), b = value.getAsJsonPrimitive();
        return a.isNumber() == b.isNumber() && a.isString() == b.isString();
    }

    private static boolean isNumber(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
    }

    private static Integer integer(JsonElement value) {
        if (!isNumber(value)) return null;
        try {
            return new BigDecimal(value.getAsString()).intValueExact();
        } catch (NumberFormatException | ArithmeticException invalid) {
            return null;
        }
    }

    private static Boolean bool(JsonElement value) {
        if (value == null || !value.isJsonPrimitive()) return null;
        JsonPrimitive primitive = value.getAsJsonPrimitive();
        return primitive.isBoolean() ? primitive.getAsBoolean() : null;
    }

    private static Integer colour(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return null;
        String[] parts = value.getAsString().split(":");
        if (parts.length != 5) return null;
        try {
            int red = clampByte(Integer.parseInt(parts[2]));
            int green = clampByte(Integer.parseInt(parts[3]));
            int blue = clampByte(Integer.parseInt(parts[4]));
            return (red << 16) | (green << 8) | blue;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private static int clampByte(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static Integer percent(JsonElement value) {
        Integer number = integer(value);
        if (number == null) return null;
        return Math.round(HudLayout.clamp(number, 0, 255) * 100f / 255f);
    }
}
