package io.github.brainage04.brainagehud.legacy;

import static org.junit.Assert.*;

import com.google.gson.JsonObject;
import io.github.brainage04.brainagehud.shared.EnumMovementState;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class LegacyHudTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    private Path config(String relative, String content) throws IOException {
        Path path = temp.getRoot().toPath().resolve(relative);
        Files.createDirectories(path.getParent());
        return Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }

    @Test public void physicalMovementTakesPrecedenceOverLatchesAndResetsDoNotStick() throws IOException {
        config("brainagehud/legacy.json", "{\"sprintOnStartup\":false,\"sneakOnStartup\":false}");
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.toggleSprint();
        assertEquals(EnumMovementState.STANDING, hud.movement());
        hud.frame.moving = true;
        assertEquals(EnumMovementState.WALKING, hud.movement());
        hud.frame.sprinting = true;
        assertEquals(EnumMovementState.SPRINT_TOGGLED, hud.movement());
        hud.frame.sneaking = true;
        assertEquals(EnumMovementState.SNEAKING, hud.movement());
        hud.toggleSneak();
        assertEquals(EnumMovementState.SNEAK_TOGGLED, hud.movement());
        hud.settings.options.addProperty("enableToggleSneak", false);
        hud.close();
        hud.toggleSneak();
        hud.settings.options.addProperty("enableToggleSneak", true);
        assertFalse(hud.sneakToggled());
        hud.toggleSprint();
        hud.frame.sneaking = false;
        assertEquals(EnumMovementState.SPRINTING, hud.movement());
    }

    @Test public void migratedOffsetsAreSignedAndSettingsAreNotReimported() throws IOException {
        Path source = config("togglesprint/config.json", "{\"lastVersion\":5,"
                + "\"toggleMovementKeys\":{\"toggleSprint\":{\"defaultState\":false}},"
                + "\"globalGuiSettings\":{\"backdropOpacity\":128,\"textColour\":\"0:255:17:34:51\"},"
                + "\"guiElements\":{\"toggleSprintElement\":{\"coreSettings\":{\"anchorCorner\":3,\"x\":17,\"y\":11}},"
                + "\"motionTracker\":{\"coreSettings\":{\"anchorCorner\":8,\"x\":8,\"y\":-12}}}}");
        byte[] before = Files.readAllBytes(source);
        Settings settings = new Settings(temp.getRoot());
        assertEquals(50, settings.renderer.get("backdropOpacity").getAsInt());
        assertEquals(0x112233, settings.renderer.get("textColour").getAsInt());
        Panel movement = new Panel(settings, "toggleSprint");
        movement.begin(640);
        movement.box(80, 15);
        movement.place(640, 360);
        assertEquals(543, movement.left);
        assertEquals(334, movement.top);
        Panel motion = new Panel(settings, "motion");
        motion.begin(640);
        motion.box(120, 30);
        motion.place(640, 360);
        assertEquals(256, motion.left);
        assertEquals(171, motion.top);
        assertFalse(settings.on("sprintOnStartup"));
        settings.options.addProperty("sprintOnStartup", true);
        assertTrue(settings.save());
        assertTrue(new Settings(temp.getRoot()).on("sprintOnStartup"));
        assertArrayEquals(before, Files.readAllBytes(source));
    }

    @Test public void migratedBrainageSettingsWinOverOlderToggleSprintCopy() throws IOException {
        config("togglesprint/config.json", "{\"globalGuiSettings\":{\"paddingInPixels\":7}}");
        config("brainagehud/config.json", "{\"globalGuiSettings\":{\"paddingInPixels\":4}}");
        Settings settings = new Settings(temp.getRoot());
        assertEquals(4, settings.renderer.get("elementPadding").getAsInt());
    }

    @Test public void aliasedDirectoriesCannotOverwriteOriginalWaypoints() throws IOException {
        Path path = config("togglesprint/waypoints.json", "{}");
        try {
            Files.createSymbolicLink(temp.getRoot().toPath().resolve("brainagehud"), path.getParent());
        } catch (UnsupportedOperationException | IOException unsupported) {
            org.junit.Assume.assumeNoException(unsupported);
        }
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.frame.world = "singleplayer/test";
        hud.createWaypoint();
        assertTrue(hud.waypointNames().isEmpty());
        assertFalse(Files.exists(path.resolveSibling("elements.json")));
        assertEquals("{}", new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
    }

    @Test public void oldSeparateTrackersPreserveHiddenRowsAndProjectileSelection() throws IOException {
        config("togglesprint/config.json", "{\"lastVersion\":1,\"guiElements\":{"
                + "\"rotationTracker\":{\"coreSettings\":{\"isEnabled\":false}},"
                + "\"pingTracker\":{\"coreSettings\":{\"isEnabled\":true}},"
                + "\"tpsTracker\":{\"coreSettings\":{\"isEnabled\":false}}},"
                + "\"inventoryTrackers\":{\"projectileTracker\":{\"itemTypes\":[1,2]}}}");
        Settings settings = new Settings(temp.getRoot());
        assertFalse(settings.panel("position").get("showRotation").getAsBoolean());
        assertFalse(settings.panel("network").get("showTps").getAsBoolean());
        assertTrue(settings.panel("network").get("showPing").getAsBoolean());
        JsonObject projectiles = settings.panel("projectile");
        assertFalse(projectiles.get("showArrows").getAsBoolean());
        assertTrue(projectiles.get("showSnowballs").getAsBoolean());
        assertTrue(projectiles.get("showEggs").getAsBoolean());
        assertFalse(projectiles.get("showEnderPearls").getAsBoolean());
    }

    @Test public void columnSkipsHiddenParentAndBreaksCycles() {
        Settings settings = new Settings(temp.getRoot());
        Panel a = new Panel(settings, "position"), b = new Panel(settings, "performance"), c = new Panel(settings, "network");
        Map<String, Panel> names = new LinkedHashMap<>();
        for (Panel panel : new Panel[] {a, b, c}) {
            names.put(panel.name, panel);
            panel.core.addProperty("x", 12);
            panel.core.addProperty("y", 10);
            panel.core.addProperty("elementAnchor", "TOP_LEFT");
            panel.link.addProperty("side", "BELOW");
            panel.begin(320);
        }
        a.link.addProperty("element", c.name);
        b.link.addProperty("element", a.name);
        c.link.addProperty("element", b.name);
        a.box(100, 37);
        c.box(100, 26);
        c.resolve(names);
        a.resolve(names);
        c.place(320, 240);
        assertEquals(12, c.left);
        assertEquals(47, c.top);
    }

    @Test public void textGeometryDiscountsFontWhitespaceAndCorrectsOnlyWideParentheses() {
        assertEquals(87, HudLayout.textWidth(80, 2));
        assertEquals(15, HudLayout.textHeight(1, 2));
        assertEquals(37, HudLayout.textHeight(3, 2));
        assertEquals(4, HudLayout.movementAdvance('(', 5));
        assertEquals(6, HudLayout.movementAdvance(')', 6));
        assertEquals(5, HudLayout.movementAdvance('[', 5));
        assertEquals(-1, HudLayout.align(1, 10, 11));
        assertEquals(102, HudLayout.backdropAlpha(40));
        assertEquals("[15]", HudLayout.chunk(-0.01));
        assertEquals("[00]", HudLayout.chunk(-16.0));
        assertEquals("SW (-X, +Z)", HudLayout.yawLabel(382.5f));
        assertEquals("C: 4/90", HudLayout.sectionCount("C: 4/90. F: 3, O: 1"));
        assertEquals("E: 15/31", HudLayout.entityCount("E: 15/31, B: 0, I: 16"));
        assertEquals("", HudLayout.entityCount("no data"));
        assertEquals("00:00:00", HudLayout.time(ZonedDateTime.parse("2026-01-01T00:00:00Z"), false));
    }

    @Test public void waypointChangesSurviveRestartAndStayWithinWorldAndDimension() throws IOException {
        Path old = config("togglesprint/waypoints.json", "{\"singleplayer/A\":[{\"name\":\"Portal\",\"dimension\":-1}]}");
        byte[] before = Files.readAllBytes(old);
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.frame.world = "singleplayer/A";
        hud.frame.x = -0.125;
        hud.command("waypoints", new String[] {"add", "\"Main", "base\""});
        hud.command("waypoints", new String[] {"add", "PORTAL", "3", "4", "5"});
        assertEquals(-1, hud.waypoints.find("main base").x);
        assertEquals(-1, hud.waypoints.find("Portal").dimension);
        hud.settings.options.addProperty("showWorldCentre", false);
        StringBuilder shown = new StringBuilder();
        hud.drawWaypoints((x, y, z, colour, name, beam, marker, label, always, scale) -> shown.append(name));
        assertEquals("Main base", shown.toString());
        hud.frame.world = "singleplayer/B";
        assertTrue(hud.waypoints.current().isEmpty());
        LegacyHud reload = new LegacyHud(temp.getRoot());
        reload.frame.world = "singleplayer/A";
        assertEquals(-1, reload.waypoints.find("Main base").x);
        reload.command("waypoints", new String[] {"remove", "Portal"});
        assertNull(reload.waypoints.find("Portal"));
        assertArrayEquals(before, Files.readAllBytes(old));
    }

    @Test public void quickWaypointFillsFirstFreeNumberAndRejectsFormattedNames() {
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.frame.world = "singleplayer/test";
        hud.frame.z = -7.1;
        hud.createWaypoint();
        hud.createWaypoint();
        hud.command("waypoints", new String[] {"remove", "\"Waypoint", "1\""});
        hud.frame.z = -6.9;
        hud.createWaypoint();
        assertEquals(-7, hud.waypoints.find("Waypoint 1").z);
        assertEquals(-8, hud.waypoints.find("Waypoint 2").z);
        hud.command("waypoints", new String[] {"add", "§aBad"});
        assertNull(hud.waypoints.find("§aBad"));
    }

    @Test public void packetHistoryWeightsIntervalsAndResetsWhenServerClockRewinds() {
        History history = new History();
        history.timePacket(100, 0, 2);
        history.timePacket(120, 1_000_000_000L, 2);
        history.timePacket(140, 4_000_000_000L, 2);
        assertEquals(10, history.tps, 0.001);
        history.timePacket(5, 5_000_000_000L, 2);
        assertEquals(-1, history.tps, 0.001);
    }

    @Test public void logCountsNetChangesRatherThanSlotMovesOrRejoins() {
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.settings.panel("itemLog").getAsJsonObject("coreSettings").addProperty("enabled", true);
        hud.frame.clearLists();
        hud.frame.slot("Arrow", 16, false, "Arrows", null);
        hud.tick();
        hud.frame.clearLists();
        hud.frame.slot("Arrow", 7, false, "Arrows", null);
        hud.frame.slot("Arrow", 9, false, "Arrows", null);
        hud.tick();
        assertTrue(hud.history.changes.isEmpty());
        hud.frame.clearLists();
        hud.frame.slot("Arrow", 12, false, "Arrows", null);
        hud.tick();
        assertEquals(-4, hud.history.changes.getFirst().delta);
        hud.frame.clearLists();
        hud.tick();
        assertEquals(-16, hud.history.changes.getFirst().delta);
        hud.disconnect();
        hud.frame.clearLists();
        hud.frame.slot("Arrow", 3, false, "Arrows", null);
        hud.tick();
        assertTrue(hud.history.changes.isEmpty());
    }

    @Test public void invalidFullbrightLeavesPreviousLightChoiceIntact() {
        File root = temp.getRoot();
        LegacyHud hud = new LegacyHud(root);
        hud.command("fullbright", new String[] {"-0.25"});
        hud.command("fullbright", new String[] {"NaN"});
        hud.command("fullbright", new String[] {"1.01"});
        assertEquals(-0.25f, new LegacyHud(root).fullbright(), 0f);
    }
}
