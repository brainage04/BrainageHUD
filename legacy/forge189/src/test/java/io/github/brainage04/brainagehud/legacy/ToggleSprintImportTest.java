package io.github.brainage04.brainagehud.legacy;

import static org.junit.Assert.*;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class ToggleSprintImportTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    private Path source() throws IOException {
        return Files.createDirectories(temp.getRoot().toPath().resolve("togglesprint")).resolve("config.json");
    }

    private LegacyHud fixture(String version) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/config-" + version + ".json")) {
            Files.copy(in, source());
        }
        return new LegacyHud(temp.getRoot());
    }

    @Test public void oldColourIndexAndSplitTrackersKeepTheirPresentation() throws IOException {
        LegacyHud hud = fixture("1.2.3");
        assertFalse(hud.sprintToggled());
        assertFalse(hud.sneakToggled());
        hud.toggleSprint();
        hud.toggleSneak();
        assertTrue(hud.sprintToggled());
        assertTrue(hud.sneakToggled());
        Settings settings = new Settings(temp.getRoot());
        assertEquals(0x55ffff, settings.renderer.get("textColour").getAsInt());
        assertEquals(3, settings.renderer.get("elementPadding").getAsInt());
        Panel position = new Panel(settings, "position");
        assertEquals(25, position.core.get("x").getAsInt());
        assertEquals(4, position.value("positionDecimalPlaces"));
        assertFalse(position.on("cCounter"));
        assertTrue(position.on("eCounter"));
        assertTrue(position.on("showDirection"));
        assertFalse(position.on("showRotation"));
        Panel clock = new Panel(settings, "dateTime");
        assertTrue(clock.on("showTime"));
        assertFalse(clock.on("twelveHourFormat"));
        assertFalse(clock.on("showDate"));
        assertTrue(clock.on("showTimezone"));
        assertEquals(-10, clock.core.get("x").getAsInt());
        Panel equipment = new Panel(settings, "armourInfo");
        assertTrue(equipment.on("showMainHand") && equipment.on("showArmour"));
        assertTrue(equipment.on("showItemNames") && equipment.on("showDurabilityBar"));
        assertEquals("PERCENTAGE", equipment.string("durabilityFormat"));
        assertEquals(1, equipment.value("durabilityDecimalPlaces"));
        assertTrue(new Panel(settings, "projectile").on("showSlotCounts"));
        assertFalse(new Panel(settings, "food").on("showSlotCounts"));
    }

    @Test public void parityConfigRetainsOverridesAndDisabledStartupLatches() throws IOException {
        LegacyHud hud = fixture("1.0.0");
        assertFalse(hud.sneakToggled());
        hud.toggleSprint();
        assertFalse(hud.sprintToggled());
        assertEquals(0.5f, hud.fullbright(), 0f);
        assertTrue(hud.blacklisted("smite"));
        assertFalse(hud.highlightMaxLevelEnchants());
        assertFalse(hud.settings.on("showInWorld"));
        Panel motion = new Panel(hud.settings, "motion");
        motion.begin(640);
        assertTrue(motion.enabled());
        assertFalse(motion.shadow);
        assertEquals(0xffffffff, motion.colour);
        assertEquals(99, motion.background >>> 24);
        Panel keys = new Panel(hud.settings, "keystrokes");
        assertEquals("LEFT_CLICK", keys.string("clicksPerSecondFormat"));
        assertEquals(39, keys.value("keyBackdropOpacity"));
        assertTrue(new Panel(hud.settings, "reach").on("updateOnAttackClick"));
        assertFalse(new Panel(hud.settings, "statusEffect").on("showDurations"));
    }

    @Test public void olderParityControlsAndRotationMergeIntoModernFields() throws IOException {
        String old = "{\"lastVersion\":1,\"brainageHudParity\":{\"fullbright\":true,\"keystrokes\":{\"showCps\":true}},"
                + "\"guiElements\":{\"positionTracker\":{\"showFacing\":false,\"showChunkCoordinates\":false},"
                + "\"rotationTracker\":{\"coreSettings\":{\"isEnabled\":true},\"dependOnFarmingTool\":true,\"decimals\":3},"
                + "\"pingTracker\":{\"coreSettings\":{\"isEnabled\":false,\"anchorCorner\":2,\"y\":40},\"showColor\":false},"
                + "\"tpsTracker\":{\"coreSettings\":{\"isEnabled\":true},\"intervalsTracked\":7}}}";
        Files.write(source(), old.getBytes(StandardCharsets.UTF_8));
        LegacyHud hud = new LegacyHud(temp.getRoot());
        assertEquals(1, hud.fullbright(), 0f);
        assertEquals("BOTH", new Panel(hud.settings, "keystrokes").string("clicksPerSecondFormat"));
        Panel position = new Panel(hud.settings, "position");
        assertTrue(position.on("showDirection") && position.on("showRotation") && position.on("rotationOnlyWithFarmingTool"));
        assertEquals(3, position.value("rotationDecimalPlaces"));
        assertFalse(position.on("showChunkPosition"));
        Panel network = new Panel(hud.settings, "network");
        assertTrue(network.enabled() && network.on("showTps"));
        assertFalse(network.on("showPing"));
        assertFalse(network.on("colourValues"));
        assertEquals(7, network.value("tpsIntervalsTracked"));
        assertEquals(-40, network.core.get("y").getAsInt());
    }

    @Test public void bothNetworkTrackersHiddenCanBeEnabledTogether() throws IOException {
        Files.write(source(), ("{\"lastVersion\":4,\"guiElements\":{\"pingTracker\":{\"coreSettings\":{\"isEnabled\":false}},"
                + "\"tpsTracker\":{\"coreSettings\":{\"isEnabled\":false}}}}").getBytes(StandardCharsets.UTF_8));
        Panel network = new Panel(new Settings(temp.getRoot()), "network");
        assertFalse(network.enabled());
        assertTrue(network.on("showPing") && network.on("showTps"));
    }

    @Test public void newerSourceIsNotPartiallyImportedOrOverwritten() throws IOException {
        byte[] unknown = "{\"lastVersion\":999,\"brainageHudParity\":{\"fullbright\":1}}".getBytes(StandardCharsets.UTF_8);
        Files.write(source(), unknown);
        assertEquals(0, new LegacyHud(temp.getRoot()).fullbright(), 0f);
        assertArrayEquals(unknown, Files.readAllBytes(source()));
    }

    @Test public void absentAndInvalidFieldsInheritDefaultsWhileUnknownSettingsSurvive() throws IOException {
        Settings initial = new Settings(temp.getRoot());
        assertEquals(Settings.defaults("elements"), initial.read(initial.file("elements")));
        Files.write(initial.file("renderer"), "{\"textColour\":null,\"screenMargin\":false,\"extra\":42}".getBytes(StandardCharsets.UTF_8));
        Files.write(initial.file("elements"), "{\"positionHudConfig\":null}".getBytes(StandardCharsets.UTF_8));
        Settings loaded = new Settings(temp.getRoot());
        assertEquals(Settings.defaults("elements").get("positionHudConfig"), loaded.panel("position"));
        assertEquals(Settings.defaults("renderer").get("screenMargin"), loaded.renderer.get("screenMargin"));
        assertEquals(Settings.defaults("renderer").get("textColour"), loaded.renderer.get("textColour"));
        assertTrue(loaded.save());
        assertEquals(42, new Settings(temp.getRoot()).renderer.get("extra").getAsInt());
    }

    @Test public void damagedFilesCannotBeReplacedByASave() throws IOException {
        Settings initial = new Settings(temp.getRoot());
        for (byte[] bad : new byte[][] {"{broken:".getBytes(StandardCharsets.UTF_8), {(byte) 0xc3, 0x28}}) {
            Files.write(initial.file("legacy"), bad);
            Settings loaded = new Settings(temp.getRoot());
            assertFalse(loaded.save());
            assertArrayEquals(bad, Files.readAllBytes(initial.file("legacy")));
        }
    }

    @Test public void concurrentSavesPublishCompleteSettingsAndCloseReaders() throws Exception {
        Settings settings = fixture("1.2.3").settings;
        settings.options.addProperty("fullbright", 0.75);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<?>> jobs = new ArrayList<>();
        try {
            for (int i = 0; i < 4; i++) jobs.add(pool.submit(() -> {
                start.await();
                for (int n = 0; n < 8; n++) {
                    assertTrue(settings.save());
                    JsonObject saved = settings.read(settings.file("legacy"));
                    assertEquals(settings.options, saved);
                }
                return null;
            }));
            start.countDown();
            for (Future<?> job : jobs) job.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(0.75, new LegacyHud(temp.getRoot()).fullbright(), 0);
        Path descriptors = java.nio.file.Paths.get("/proc/self/fd");
        if (!Files.isDirectory(descriptors)) return;
        Path target = settings.directory.toRealPath();
        try (java.nio.file.DirectoryStream<Path> open = Files.newDirectoryStream(descriptors)) {
            for (Path fd : open) {
                try {
                    assertFalse("Config reader still open: " + fd, Files.readSymbolicLink(fd).startsWith(target));
                } catch (java.nio.file.NoSuchFileException closed) {
                    // A descriptor in the process may close between listing and readlink.
                }
            }
        }
    }

    @Test public void waypointEditorRejectsUnsafeNamesWithoutResurrectingDeletions() throws IOException {
        Path old = source().resolveSibling("waypoints.json");
        Files.write(old, "{\"singleplayer/A\":[{\"name\":\"Old base\"}]}".getBytes(StandardCharsets.UTF_8));
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.frame.world = "singleplayer/A";
        assertTrue(hud.waypoints.remove(hud.waypoints.find("Old base")));
        String max = String.join("", Collections.nCopies(64, "a"));
        Waypoints.Point p = hud.waypoints.create();
        for (String name : new String[] {" ", max + "b", "My \"Base\"", "Base\nHome", "B\u0000ase", "B\u007fase"}) {
            p.name = name;
            assertNotNull(hud.waypoints.store(null, p));
        }
        p.name = max;
        assertNull(hud.waypoints.store(null, p));
        hud.command("waypoints", new String[] {"add", "\"Café", "山", "Base\""});
        hud.command("waypoints", new String[] {"add", "\"Broken"});
        LegacyHud reload = new LegacyHud(temp.getRoot());
        reload.frame.world = hud.frame.world;
        assertNull(reload.waypoints.find("Old base"));
        assertNull(reload.waypoints.find("Broken"));
        assertNotNull(reload.waypoints.find(max));
        assertNotNull(reload.waypoints.find("Café 山 Base"));
    }
}
