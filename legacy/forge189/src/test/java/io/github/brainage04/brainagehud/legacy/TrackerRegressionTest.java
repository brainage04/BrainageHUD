package io.github.brainage04.brainagehud.legacy;

import static org.junit.Assert.*;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class TrackerRegressionTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    @Test public void shrinkingTheTpsWindowDropsOldReportsAndResetForgetsTheBaseline() {
        History samples = new History();
        samples.timePacket(10, 0, 3);
        assertEquals(-1, samples.tps, 0);
        samples.timePacket(30, 4_000_000_000L, 3);
        assertEquals(5, samples.tps, 0);
        samples.timePacket(50, 5_000_000_000L, 1);
        assertEquals(20, samples.tps, 0);
        samples.timePacket(70, 5_100_000_000L, 1);
        assertEquals(20, samples.tps, 0);
        samples.reset();
        samples.timePacket(90, 6_100_000_000L, 1);
        assertEquals(-1, samples.tps, 0);
    }

    @Test public void transientClicksAndPingSamplesDoNotFollowThePlayerBetweenWorlds() {
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.settings.panel("network").addProperty("updatePingTickInterval", 1);
        hud.settings.panel("network").addProperty("pingIntervalsTracked", 2);
        hud.history.left.add(System.nanoTime() - 2_000_000_000L);
        hud.frame.attack = true;
        hud.frame.ping = 300;
        hud.tick();
        assertTrue(hud.history.left.isEmpty());
        assertTrue(hud.history.attackPressed);
        hud.frame.ping = 20;
        hud.tick();
        assertFalse(hud.history.attackPressed);
        hud.frame.ping = 40;
        hud.tick();
        assertEquals(30, hud.history.ping);
        hud.leftClick();
        hud.rightClick();
        hud.disconnect();
        assertTrue(hud.history.left.isEmpty() && hud.history.right.isEmpty());
        assertEquals(-1, hud.history.ping);
        hud.frame.ping = 80;
        hud.tick();
        assertEquals(80, hud.history.ping);
        assertTrue(hud.history.attackPressed);
    }

    @Test public void itemLogTotalsSplitStacksAndCancelsOppositeChanges() {
        LegacyHud hud = new LegacyHud(temp.getRoot());
        hud.settings.panel("itemLog").getAsJsonObject("coreSettings").addProperty("enabled", true);
        inventory(hud, 5, 3);
        inventory(hud, 8);
        assertTrue(hud.history.changes.isEmpty());
        inventory(hud, 3, 2);
        assertEquals(-3, hud.history.changes.getFirst().delta);
        inventory(hud);
        assertEquals(-8, hud.history.changes.getFirst().delta);
        inventory(hud, 8);
        assertTrue(hud.history.changes.isEmpty());
        hud.disconnect();
        inventory(hud, 1);
        assertTrue(hud.history.changes.isEmpty());
    }

    private static void inventory(LegacyHud hud, int... counts) {
        hud.frame.clearLists();
        for (int count : counts) hud.frame.slot("Apple", count, true, null, "Apple");
        hud.tick();
    }

    @Test public void importedOffsetsUseTheCorrectEdgeForAllNineAnchorPositions() {
        Settings settings = new Settings(temp.getRoot());
        settings.renderer.addProperty("avoidVanillaHud", false);
        for (int i = 0; i < 9; i++) {
            String old = "{\"guiElements\":{\"toggleSprintElement\":{\"coreSettings\":{\"anchorCorner\":" + i
                    + ",\"x\":12,\"y\":20}}}}";
            Migration.importSettings(new com.google.gson.JsonParser().parse(old).getAsJsonObject(), settings);
            Panel panel = new Panel(settings, "toggleSprint");
            panel.begin(640);
            panel.box(80, 20);
            panel.place(640, 360);
            int[] x = {12, 548, 12, 548, 12, 548, 274, 274, 274};
            int[] y = {20, 20, 320, 320, 160, 160, 20, 320, 160};
            assertEquals("anchor " + i, x[i], panel.left);
            assertEquals("anchor " + i, y[i], panel.top);
        }
    }
}
