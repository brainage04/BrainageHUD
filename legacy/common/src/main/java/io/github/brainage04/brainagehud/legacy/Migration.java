package io.github.brainage04.brainagehud.legacy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
        if (old.has("lastVersion") && old.get("lastVersion").getAsInt() > 5) {
            throw new IllegalArgumentException("Unknown ToggleSprint settings version");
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
        if (global.has("textColour")) renderer.addProperty("textColour", colour(global.get("textColour")));
        else if (global.has("primaryColour")) {
            int index = global.get("primaryColour").getAsInt();
            if (index >= 0 && index < PRIMARY.length) renderer.addProperty("textColour", PRIMARY[index]);
        }
        if (global.has("backdropOpacity")) renderer.addProperty("backdropOpacity", percent(global.get("backdropOpacity")));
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
        if (coordinates.has("showFacing")) {
            position.addProperty("showDirection", coordinates.get("showFacing").getAsBoolean()
                    || visibility.has("isEnabled") && visibility.get("isEnabled").getAsBoolean());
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
        if (markers.has("worldCentreColour")) settings.options.addProperty("worldCentreColour", colour(markers.get("worldCentreColour")));
        copyMatching(child(parity, "enchantInfo"), settings.options);
        if (parity.has("fullbright")) {
            JsonElement light = parity.get("fullbright");
            settings.options.addProperty("fullbright", light.getAsJsonPrimitive().isBoolean()
                    ? (light.getAsBoolean() ? 1f : 0f) : light.getAsFloat());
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
        if (panel.has("timeFormat")) {
            int time = panel.get("timeFormat").getAsInt();
            target.addProperty("showTime", time != 2);
            target.addProperty("twelveHourFormat", time != 1);
        }
        if (key.equals("projectileTracker") && panel.has("itemTypes")) {
            String[] options = {"showArrows", "showSnowballs", "showEggs", "showEnderPearls"};
            for (String option : options) target.addProperty(option, false);
            for (JsonElement type : panel.getAsJsonArray("itemTypes")) {
                int i = type.getAsInt();
                if (i >= 0 && i < options.length) target.addProperty(options[i], true);
            }
        }
        if (panel.has("clicksPerSecondFormat")) {
            String[] modes = {"NONE", "LEFT_CLICK", "RIGHT_CLICK", "BOTH"};
            target.addProperty("clicksPerSecondFormat", modes[HudLayout.clamp(panel.get("clicksPerSecondFormat").getAsInt(), 0, 3)]);
        } else if (key.equals("keystrokes") && panel.has("showCps")) {
            target.addProperty("clicksPerSecondFormat", panel.get("showCps").getAsBoolean() ? "BOTH" : "NONE");
        }
        if (panel.has("keyBackdropOpacity")) target.addProperty("keyBackdropOpacity", percent(panel.get("keyBackdropOpacity")));
        if (key.equals("equipmentTracker") && panel.has("prefixFormat")) {
            target.addProperty("showItemNames", panel.get("prefixFormat").getAsInt() == 1);
        }
        if (panel.has("durabilityFormat")) {
            String[] modes = {"PERCENTAGE", "BOTH_NUMBERS", "FIRST_NUMBER"};
            target.addProperty("durabilityFormat", modes[HudLayout.clamp(panel.get("durabilityFormat").getAsInt(), 0, 2)]);
        }
        if (key.equals("equipmentTracker") && panel.has("itemTypes")) {
            boolean hand = false, armour = false;
            for (JsonElement id : panel.getAsJsonArray("itemTypes")) {
                if (id.getAsInt() == 0) hand = true;
                else armour = true;
            }
            target.addProperty("showMainHand", hand);
            target.addProperty("showArmour", armour);
        }
        if (!panel.has("coreSettings")) return;
        JsonObject original = panel.getAsJsonObject("coreSettings");
        JsonObject core = target.getAsJsonObject("coreSettings");
        copy(original, "isEnabled", core, "enabled");
        if (original.has("anchorCorner")) {
            String anchor = ANCHORS[HudLayout.clamp(original.get("anchorCorner").getAsInt(), 0, 8)];
            core.addProperty("elementAnchor", anchor);
            for (String axis : new String[] {"x", "y"}) {
                if (!original.has(axis)) continue;
                double offset = original.get(axis).getAsDouble();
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
            override.addProperty("value", option.equals("textColour") ? colour(value)
                    : option.equals("backdropOpacity") ? percent(value) : value.getAsInt());
        }
        if (from.has("overrideTextShadows") && from.get("overrideTextShadows").getAsBoolean()) {
            copy(from, "textShadows", to, "textShadows");
        }
    }

    private static boolean shown(JsonObject element) {
        JsonObject core = child(element, "coreSettings");
        return core.has("isEnabled") && core.get("isEnabled").getAsBoolean();
    }

    private static JsonObject child(JsonObject root, String key) {
        return root.has(key) && root.get(key).isJsonObject() ? root.getAsJsonObject(key) : new JsonObject();
    }

    private static void copyMatching(JsonObject from, JsonObject to) {
        for (Map.Entry<String, JsonElement> e : from.entrySet()) {
            JsonElement expected = to.get(e.getKey());
            if (expected != null && expected.isJsonPrimitive() && e.getValue().isJsonPrimitive()
                    && expected.getAsJsonPrimitive().isString() == e.getValue().getAsJsonPrimitive().isString()) {
                to.add(e.getKey(), e.getValue());
            }
        }
    }

    private static void copy(JsonObject from, String key, JsonObject to, String dest) {
        if (from.has(key) && from.get(key).isJsonPrimitive()) to.add(dest, from.get(key));
    }

    private static int colour(JsonElement value) {
        String[] parts = value.getAsString().split(":");
        if (parts.length != 5) return 0xffffff;
        return (Integer.parseInt(parts[2]) << 16) | (Integer.parseInt(parts[3]) << 8) | Integer.parseInt(parts[4]);
    }

    private static int percent(JsonElement value) {
        return Math.round(HudLayout.clamp(value.getAsInt(), 0, 255) * 100f / 255f);
    }
}
