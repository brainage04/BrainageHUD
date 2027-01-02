package io.github.brainage04.brainagehud.legacy;

import static org.junit.Assert.*;

import com.google.gson.JsonObject;
import io.github.brainage04.brainagehud.shared.CaptureInputs;
import io.github.brainage04.brainagehud.shared.EnumMovementState;
import java.awt.Point;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormatSymbols;
import java.time.ZonedDateTime;
import java.util.Arrays;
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

    @Test public void extremeOffsetsStayOnTheRequestedEdgeWithoutWrapping() {
        Settings settings = new Settings(temp.getRoot());
        Panel panel = new Panel(settings, "toggleSprint");
        for (String anchor : new String[]{"TOP_LEFT", "CENTER", "BOTTOM_RIGHT"}) {
            panel.core.addProperty("elementAnchor", anchor);
            panel.core.addProperty("x", Integer.MAX_VALUE);
            panel.core.addProperty("y", Integer.MAX_VALUE);
            panel.begin(640);
            panel.box(80, 15);
            panel.place(640, 360);
            assertEquals(anchor, 640 - 80 - settings.margin(), panel.left);
            assertEquals(anchor, 360 - 15 - settings.margin(), panel.top);

            panel.core.addProperty("x", Integer.MIN_VALUE);
            panel.core.addProperty("y", Integer.MIN_VALUE);
            panel.begin(640);
            panel.box(80, 15);
            panel.place(640, 360);
            assertEquals(anchor, settings.margin(), panel.left);
            assertEquals(anchor, settings.margin(), panel.top);
        }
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
        assertEquals(4, HudLayout.stockAdvance('(', 5));
        assertEquals(6, HudLayout.stockAdvance(')', 6));
        assertEquals(5, HudLayout.stockAdvance('[', 5));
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

    @Test public void fishingDescribesThePoolWithoutApplyingModernTreasureRestrictions() {
        assertTrue(Fishing.openWater(-20, 6, 42, (x, y, z) -> y <= 6 ? Fishing.Layer.SOURCE : Fishing.Layer.CLEAR));
        assertFalse(Fishing.openWater(-20, 6, 42, (x, y, z) ->
                x == -22 && y == 5 && z == 44 ? Fishing.Layer.BLOCKED : Fishing.Layer.SOURCE));
        assertFalse(Fishing.openWater(-20, 6, 42, (x, y, z) ->
                y == 7 ? Fishing.Layer.CLEAR : Fishing.Layer.SOURCE));
        HudFrame frame = new HudFrame();
        Fishing.catchInfo(frame, false, 1, 0);
        assertEquals(Arrays.asList("Open water: no", "Treasure: possible", "Chances: Fish 87%, Treasure 6%, Junk 7%"),
                frame.fishing);
        frame.clearLists();
        Fishing.catchInfo(frame, true, 3, 3);
        assertEquals(Arrays.asList("Open water: yes", "Treasure: possible", "Chances: Fish 95%, Treasure 5%, Junk 0%"),
                frame.fishing);
        frame.clearLists();
        Fishing.catchInfo(frame, true, 0, 5);
        assertEquals("Treasure: impossible", frame.fishing.get(1));
    }

    @Test public void subtitlesUseTheListenersViewRatherThanABlockDistanceThreshold() {
        HudFrame f = new HudFrame();
        f.eyeY = 5.62;
        History history = new History();
        history.sound("mob.cow.say", -3, 4, 6, 1, false);
        History.Sound cow = history.sounds.get("Cow moos");
        assertEquals(0, cow.side(f));
        f.yaw = 90;
        assertEquals(-1, cow.side(f));
        f.yaw = -90;
        assertEquals(1, cow.side(f));
        f.yaw = 0;
        f.pitch = -90;
        assertEquals(1, cow.side(f));
        assertEquals(-1, new History.Sound(0.1, f.eyeY, 0, 1, false).side(f));
        assertEquals(0, new History.Sound(0, f.eyeY, -1, 1, false).side(f));
        assertFalse(new History.Sound(20, f.eyeY, 0, 1, false).inRange(f));
        assertTrue(new History.Sound(20, f.eyeY, 0, 2, false).inRange(f));
        history.sound("step.grass", 0, 0, 0, 1, false);
        history.sound("mob.skeleton.step", 1, 0, 0, 1, false);
        history.sound("music.game", 0, 0, 0, 1, false);
        assertArrayEquals(new String[] {"Cow moos", "Footsteps"}, history.sounds.keySet().toArray());
        assertEquals("Enderman teleports", LegacySubtitles.caption("mob.endermen.portal"));
        assertEquals("Skeleton Horse hurts", LegacySubtitles.caption("mob.horse.skeleton.hit"));
        assertEquals("Chest opens", LegacySubtitles.caption("random.chestopen"));
        assertEquals("Thunder roars", LegacySubtitles.caption("ambient.weather.thunder"));
    }

    @Test public void pingUnitsKeepTheColourAtEveryBoundary() {
        LegacyHud hud = panels("network");
        int[] ping = {0, 49, 50, 99, 100, 199, 200, 299, 300};
        for (int i = 0; i < ping.length; i++) {
            hud.history.ping = ping[i];
            Drawing drawing = draw(hud);
            assertTrue(drawing.points.containsKey("§" + "22aaeecc4".charAt(i) + ping[i] + "ms"));
        }
        hud.settings.panel("network").addProperty("colourValues", false);
        assertTrue(draw(hud).points.containsKey("300ms"));
    }

    @Test public void effectTextSpansTheIconAndRespectsDurationAndIconSwitches() {
        LegacyHud hud = panels("statusEffect");
        hud.frame.effect("Speed", 1, 117 * 20 + 19, 0);
        Drawing drawing = draw(hud);
        Point name = drawing.points.get("Speed II");
        assertEquals(new Point(name.x - 22, name.y - 1), drawing.points.get("effect0"));
        assertEquals(new Point(name.x, name.y + 9), drawing.points.get("1:57"));
        assertEquals(Integer.valueOf(0xffffffff), drawing.colours.get("Speed II"));
        hud.settings.panel("statusEffect").addProperty("showIcons", false);
        drawing = draw(hud);
        assertTrue(drawing.points.containsKey("Speed II: "));
        assertFalse(drawing.points.containsKey("effect0"));
        hud.settings.panel("statusEffect").addProperty("showDurations", false);
        assertFalse(draw(hud).points.containsKey("1:57"));
        assertEquals("1:00:03", HudLayout.duration(3603 * 20));
    }

    @Test public void compactEnchantmentsStayGreyAcrossWrapsAndLogIconsFollowTheirRows() {
        LegacyHud hud = panels("itemLog", "enchantInfo", "food");
        hud.tick();
        hud.frame.clearLists();
        hud.frame.heldName = "Diamond Pickaxe";
        hud.frame.enchant("minecraft:silk_touch", "Silk Touch", 1, 1);
        hud.frame.availableEnchant("minecraft:efficiency", "Efficiency", 5);
        hud.frame.availableEnchant("minecraft:unbreaking", "Unbreaking", 3);
        hud.frame.slot("Apple", 3, true, null, "apple");
        hud.frame.slot("Apple", 5, true, null, "apple");
        hud.frame.slot("Diamond Pickaxe", 1, false, null, "pick");
        hud.tick();
        Drawing drawing = draw(hud);
        assertTrue(drawing.points.containsKey("§7Silk Touch"));
        assertTrue(drawing.points.containsKey("§7Unbreaking"));
        assertTrue(drawing.points.containsKey("8"));
        assertEquals(drawing.points.get("§a+8x §rApple").x - 20, drawing.points.get("apple").x);
        assertEquals(drawing.points.get("§a+1x §rDiamond Pickaxe").x - 20, drawing.points.get("pick").x);
        assertTrue(drawing.points.get("apple").x > drawing.points.get("pick").x);
        hud.settings.panel("food").addProperty("showSlotCounts", true);
        assertTrue(draw(hud).points.containsKey("8 [3, 5]"));
    }

    @Test public void itemLogScaleIsClampedToTheSameRangeAsTheEditor() {
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.settings.panel("itemLog").addProperty("scalePercent", 25);
        Panel low = new Panel(hud.settings, "itemLog");
        low.begin(640);
        assertEquals(0.5f, low.scale, 0f);
        hud.settings.panel("itemLog").addProperty("scalePercent", 1000);
        Panel high = new Panel(hud.settings, "itemLog");
        high.begin(640);
        assertEquals(3.0f, high.scale, 0f);
    }

    @Test public void armourListMatchesModernLabelAndGapLayout() {
        LegacyHud hud = panels("armourInfo");
        hud.settings.panel("armourInfo").addProperty("showItemNames", true);
        hud.frame.equipment("boots", "Iron Boots", 40, 60, false);
        Drawing drawing = draw(hud);
        Point icon = drawing.points.get("boots");
        Point label = drawing.points.get("Iron Boots: ");
        Point value = drawing.points.get("20");
        assertNotNull(icon);
        assertNotNull(label);
        assertNotNull(value);
        Panel panel = null;
        for (Panel p : hud.panels.all) if (p.id.equals("armourInfo")) panel = p;
        assertNotNull(panel);
        assertEquals(16 + 2 * panel.padding, label.x - icon.x);
        assertEquals(5, label.y - icon.y);
        assertEquals(panel.left + 4 * panel.padding + 16, label.x);
        hud.settings.panel("armourInfo").addProperty("durabilityFormat", "NONE");
        Drawing withoutNumbers = draw(hud);
        assertTrue(withoutNumbers.points.containsKey("Iron Boots"));
        assertFalse(withoutNumbers.points.containsKey("Iron Boots: "));
    }

    @Test public void layoutEditorKeepsAnUnlinkedPanelWhereThePlayerMovedIt() {
        LegacyHud hud = new LegacyHud(temp.getRoot());
        Panel network = null, status = null;
        for (Panel p : hud.panels.all) {
            p.core.addProperty("enabled", p.id.equals("network") || p.id.equals("statusEffect"));
            if (p.id.equals("network")) network = p;
            if (p.id.equals("statusEffect")) status = p;
        }
        assertNotNull(network);
        assertNotNull(status);
        network.core.addProperty("elementAnchor", "TOP_RIGHT");
        network.core.addProperty("x", -5);
        network.core.addProperty("y", 5);
        status.core.addProperty("elementAnchor", "TOP_RIGHT");
        status.link.addProperty("element", network.name);
        status.link.addProperty("side", "BELOW");
        hud.openEditor();
        hud.drawEditor(new Drawing(true), 640, 360, 0, 0);
        assertTrue(network.visible());
        assertTrue(status.visible());
        int left = network.left, top = network.top;
        hud.click(left + 1, top + 1, 0);
        hud.release();
        hud.key((char) 0, 203);
        hud.drawEditor(new Drawing(true), 640, 360, 0, 0);
        assertEquals(left - 1, network.left);
        assertEquals(top, network.top);
    }

    @Test public void numberFillPadsPerformanceAndStatisticsLikeTheModernHud() {
        LegacyHud hud = panels("performance", "position");
        hud.settings.renderer.addProperty("numberSpacing", "FILL");
        JsonObject performance = hud.settings.panel("performance");
        performance.addProperty("showRamUsage", true);
        performance.addProperty("showGpuUsage", true);
        performance.addProperty("showGpuFrameTime", true);
        performance.addProperty("showCpuUsage", true);
        JsonObject position = hud.settings.panel("position");
        position.addProperty("showPosition", false);
        position.addProperty("showDirection", false);
        position.addProperty("showLight", false);
        position.addProperty("showBiome", false);
        fillSpacing(hud, "position");
        hud.frame.sectionStats = "C: 4/90. D: 1";
        hud.frame.entityStats = "E: 15/31, SD: 1";
        CaptureInputs previous = CaptureInputs.current;
        CaptureInputs.current = new CaptureInputs();
        Drawing drawing;
        try {
            drawing = draw(hud);
        } finally {
            CaptureInputs.current = previous;
        }
        String separator = String.valueOf(DecimalFormatSymbols.getInstance().getDecimalSeparator());
        assertTrue(drawing.points.containsKey("0060"));
        assertTrue(drawing.points.containsKey("025% (1024/4096MB)"));
        assertTrue(drawing.points.containsKey("045%"));
        assertTrue(drawing.points.containsKey("007" + separator + "5 ms"));
        assertTrue(drawing.points.containsKey("025%"));
        assertTrue(drawing.points.containsKey("0004/0090"));
        assertTrue(drawing.points.containsKey("0015/0031"));
    }

    @Test public void numberFillPadsBothMotionUnits() {
        LegacyHud hud = panels("motion");
        hud.settings.renderer.addProperty("numberSpacing", "FILL");
        fillSpacing(hud, "motion");
        hud.settings.panel("motion").addProperty("showBlocksPerTick", true);
        hud.frame.dx = 1.0;
        Drawing drawing = draw(hud);
        String separator = String.valueOf(DecimalFormatSymbols.getInstance().getDecimalSeparator());
        String expected = "0020" + separator + "00 m/s (001" + separator + "00 m/tick)";
        assertTrue(drawing.points.containsKey(expected));
    }

    @Test public void numberFillPadsItemLogDeltasToTheWidestRow() {
        LegacyHud hud = panels("itemLog");
        hud.settings.renderer.addProperty("numberSpacing", "FILL");
        hud.tick();
        hud.frame.clearLists();
        hud.frame.slot("Apple", 3, true, null, "apple");
        hud.frame.slot("Bread", 12, true, null, "bread");
        hud.tick();
        Drawing drawing = draw(hud);
        assertTrue(drawing.points.containsKey("§a+03x §rApple"));
        assertTrue(drawing.points.containsKey("§a+12x §rBread"));
    }

    @Test public void historyClampsPingSamplingToTheEditorBounds() {
        LegacyHud hud = panels("network");
        JsonObject network = hud.settings.panel("network");
        network.addProperty("updatePingTickInterval", 1000);
        network.addProperty("pingIntervalsTracked", 1000);
        hud.frame.ping = -1;
        hud.tick();
        hud.frame.ping = 100;
        for (int i = 0; i < 20; i++) hud.tick();
        assertEquals(100, hud.history.ping);
        hud.disconnect();
        network.addProperty("updatePingTickInterval", 1);
        for (int i = 0; i < 30; i++) {
            hud.frame.ping = 0;
            hud.tick();
        }
        hud.frame.ping = 3000;
        hud.tick();
        assertEquals(100, hud.history.ping);
    }

    @Test public void historyClampsItemLogRowsAndLifetimeToTheEditorBounds() {
        LegacyHud hud = panels("itemLog");
        JsonObject log = hud.settings.panel("itemLog");
        log.addProperty("maxEntries", 1000);
        log.addProperty("fadeSeconds", 1000);
        hud.tick();
        hud.frame.clearLists();
        fillInventory(hud, 25);
        hud.tick();
        assertEquals(20, hud.history.changes.size());
        for (int i = 0; i < 599; i++) {
            hud.frame.clearLists();
            fillInventory(hud, 25);
            hud.tick();
        }
        assertFalse(hud.history.changes.isEmpty());
        hud.frame.clearLists();
        fillInventory(hud, 25);
        hud.tick();
        assertTrue(hud.history.changes.isEmpty());
    }

    private static void fillSpacing(LegacyHud hud, String id) {
        hud.settings.panel(id).getAsJsonObject("coreSettings").getAsJsonObject("elementOverrides")
                .addProperty("numberSpacing", "FILL");
    }

    private static void fillInventory(LegacyHud hud, int count) {
        for (int i = 0; i < count; i++) {
            hud.frame.slot("Item" + i, 1, false, null, "stack" + i);
        }
    }

    private LegacyHud panels(String... ids) {
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.frame.world = "singleplayer/test";
        for (Panel p : hud.panels.all) p.core.addProperty("enabled", Arrays.asList(ids).contains(p.id));
        return hud;
    }

    private static Drawing draw(LegacyHud hud) {
        Drawing drawing = new Drawing();
        hud.panels.dirty = true;
        hud.panels.draw(drawing, 640, 360, false);
        return drawing;
    }

    /** Record the GUI coordinates of the actual panel draw calls in a fixed-width font. */
    private static final class Drawing implements HudCanvas {
        final Map<String, Point> points = new LinkedHashMap<>();
        final Map<String, Integer> colours = new LinkedHashMap<>();
        private final boolean buttons;
        private Point origin;

        private Drawing() { this(false); }
        private Drawing(boolean buttons) { this.buttons = buttons; }

        public int width(String text) { return text.replaceAll("§.", "").length() * 6; }
        public int plainWidth(String text) { return width(text); }
        public void push(int x, int y, float scale) {
            assertNull(origin);
            assertEquals(1, scale, 0);
            origin = new Point(x, y);
        }
        public void pop() { origin = null; }
        public void text(String text, int x, int y, int argb, boolean shadow) {
            points.put(text, new Point(origin.x + x, origin.y + y));
            colours.put(text, argb);
        }
        public void plainText(String label, int x, int y, int argb, boolean shadow) { text(label, x, y, argb, shadow); }
        public void item(Object stack, int x, int y) { points.put(stack.toString(), new Point(origin.x + x, origin.y + y)); }
        public void effectIcon(int index, int x, int y) { item("effect" + index, x, y); }
        public void fill(int x, int y, int w, int h, int argb) { assertTrue(w > 0 && h > 0); }
        public void button(String label, int x, int y, int width, boolean enabled, int mouseX, int mouseY) {
            if (!buttons) fail(label);
        }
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
