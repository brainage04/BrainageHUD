package io.github.brainage04.brainagehud.legacy;

import static org.junit.Assert.*;

import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class LegacyConfigRecoveryTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    private Path write(String relative, byte[] content) throws IOException {
        Path path = temp.getRoot().toPath().resolve(relative);
        Files.createDirectories(path.getParent());
        return Files.write(path, content);
    }

    private Path write(String relative, String content) throws IOException {
        return write(relative, content.getBytes(StandardCharsets.UTF_8));
    }

    @Test public void corruptOldFieldsDefaultAloneWhileValidFieldsStillImport() throws IOException {
        Path source = write("togglesprint/config.json", "{\"lastVersion\":5,"
                + "\"toggleMovementKeys\":{\"toggleSprint\":{\"isEnabled\":false}},"
                + "\"globalGuiSettings\":{\"textColour\":{},\"backdropOpacity\":128},"
                + "\"guiElements\":{"
                + "\"positionTracker\":{\"showPosition\":false,\"cCounter\":1,\"showFacing\":{}},"
                + "\"realTimeTracker\":{\"timeFormat\":{}}},"
                + "\"brainageHudParity\":{\"fullbright\":1e999,"
                + "\"waypoints\":{\"showInWorld\":false}}}");
        byte[] before = Files.readAllBytes(source);

        Settings settings = new Settings(temp.getRoot());

        assertArrayEquals(before, Files.readAllBytes(source));
        assertFalse(settings.on("enableToggleSprint"));
        assertFalse(settings.on("showInWorld"));
        assertEquals(50, settings.renderer.get("backdropOpacity").getAsInt());
        assertEquals(Settings.defaults("renderer").get("textColour"), settings.renderer.get("textColour"));
        JsonObject position = settings.panel("position");
        assertFalse(position.get("showPosition").getAsBoolean());
        assertTrue(position.get("cCounter").getAsJsonPrimitive().isBoolean());
        assertTrue(position.get("cCounter").getAsBoolean());
        assertTrue(settings.panel("dateTime").get("showTime").getAsBoolean());
        assertEquals(1.0F, settings.options.get("fullbright").getAsFloat(), 0f);
    }

    @Test public void invalidMigrationVersionLeavesDefaultsAndSourceAlone() throws IOException {
        Path source = write("togglesprint/config.json",
                "{\"lastVersion\":{},\"toggleMovementKeys\":{\"toggleSprint\":{\"isEnabled\":false}}}");
        byte[] before = Files.readAllBytes(source);
        Settings settings = new Settings(temp.getRoot());
        assertArrayEquals(before, Files.readAllBytes(source));
        assertTrue(settings.on("enableToggleSprint"));
        assertTrue(settings.on("sprintOnStartup"));
    }

    @Test public void migrationVersionCannotWrapIntoASupportedVersion() throws IOException {
        write("togglesprint/config.json",
                "{\"lastVersion\":4294967301,\"toggleMovementKeys\":{\"toggleSprint\":{\"isEnabled\":false}}}");
        assertTrue(new Settings(temp.getRoot()).on("enableToggleSprint"));
    }

    @Test public void malformedUtf8ConfigCannotBeReplacedByASave() throws IOException {
        Path dir = temp.getRoot().toPath().resolve("brainagehud");
        Files.createDirectories(dir);
        ByteArrayOutputStream bad = new ByteArrayOutputStream();
        bad.write("{\"extra\":\"x".getBytes(StandardCharsets.UTF_8));
        bad.write(0xff);
        bad.write("\"}".getBytes(StandardCharsets.UTF_8));
        Path renderer = Files.write(dir.resolve("renderer.json"), bad.toByteArray());

        Settings settings = new Settings(temp.getRoot());

        assertFalse(settings.renderer.has("extra"));
        assertFalse(settings.save());
        assertArrayEquals(bad.toByteArray(), Files.readAllBytes(renderer));
    }

    @Test public void corruptMigratedWaypointsAreNotPartiallyImported() throws IOException {
        Path source = write("togglesprint/waypoints.json", "{\"worldA\":[{\"name\":\"Keep\",\"dimension\":0}],"
                + "\"worldB\":[{\"name\":\"Bad\",\"dimension\":{}}]}");
        byte[] before = Files.readAllBytes(source);
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.frame.world = "worldA";
        assertTrue(hud.waypointNames().isEmpty());
        assertArrayEquals(before, Files.readAllBytes(source));

        hud.frame.x = 1;
        hud.frame.y = 2;
        hud.frame.z = 3;
        assertEquals("Created waypoint Waypoint 1.", hud.createWaypoint());
        Path migrated = temp.getRoot().toPath().resolve("brainagehud/waypoints.json");
        String saved = new String(Files.readAllBytes(migrated), StandardCharsets.UTF_8);
        assertTrue(saved.contains("Waypoint 1"));
        assertFalse(saved.contains("Keep"));
        assertArrayEquals(before, Files.readAllBytes(source));
    }
}
