package io.github.brainage04.brainagehud.legacy;

import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded observations belong to the current world and must not survive a disconnect. */
final class History {
    private static final long SECOND = 1_000_000_000L;
    final Deque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    final Deque<Change> changes = new ArrayDeque<>();
    final Map<String, Sound> sounds = new LinkedHashMap<>();
    private final Deque<Integer> pings = new ArrayDeque<>();
    private final Deque<Time> times = new ArrayDeque<>();
    private int tick, pingSum;
    int ping = -1;
    double tps = -1;
    boolean attackPressed;
    private boolean attackDown, trackingInventory;

    void reset() {
        tick = pingSum = 0;
        ping = -1;
        tps = -1;
        trackingInventory = attackDown = false;
        left.clear();
        right.clear();
        changes.clear();
        sounds.clear();
        times.clear();
        pings.clear();
    }

    void tick(LegacyHud hud) {
        long now = System.nanoTime();
        while (!left.isEmpty() && now - left.getFirst() >= SECOND) left.removeFirst();
        while (!right.isEmpty() && now - right.getFirst() >= SECOND) right.removeFirst();
        sounds.values().removeIf(sound -> now - sound.when >= 3 * SECOND);
        HudFrame frame = hud.frame;
        attackPressed = frame.attack && !attackDown;
        attackDown = frame.attack;
        JsonObject network = hud.settings.panel("network");
        int every = HudLayout.clamp(network.get("updatePingTickInterval").getAsInt(), 1, 20);
        if (frame.ping >= 0 && tick % every == 0) {
            pings.addLast(frame.ping);
            pingSum += frame.ping;
            int intervals = HudLayout.clamp(network.get("pingIntervalsTracked").getAsInt(), 1, 30);
            while (pings.size() > intervals) pingSum -= pings.removeFirst();
            ping = Math.round((float) pingSum / pings.size());
        }
        JsonObject log = hud.settings.panel("itemLog");
        if (log.getAsJsonObject("coreSettings").get("enabled").getAsBoolean()) {
            if (trackingInventory) {
                Map<String, HudFrame.Count> previous = frame.previousInventory;
                for (Map.Entry<String, HudFrame.Count> e : frame.inventory.entrySet()) {
                    HudFrame.Count old = previous.remove(e.getKey());
                    int delta = e.getValue().total - (old == null ? 0 : old.total);
                    if (delta != 0) record(e, delta);
                }
                for (Map.Entry<String, HudFrame.Count> e : previous.entrySet()) record(e, -e.getValue().total);
            }
            trackingInventory = true;
            int max = HudLayout.clamp(log.get("maxEntries").getAsInt(), 1, 20);
            int life = HudLayout.clamp(log.get("fadeSeconds").getAsInt(), 1, 30) * 20;
            while (changes.size() > max || !changes.isEmpty() && tick - changes.getLast().tick >= life) changes.removeLast();
        } else {
            trackingInventory = false;
            changes.clear();
        }
        tick++;
    }

    private void record(Map.Entry<String, HudFrame.Count> item, int delta) {
        Change match = null;
        for (Change change : changes) {
            if (change.name.equals(item.getKey())) {
                match = change;
                break;
            }
        }
        if (match != null) {
            changes.remove(match);
            delta += match.delta;
        }
        if (delta != 0) changes.addFirst(new Change(item.getKey(), item.getValue().stack, delta, tick));
    }

    int alpha(Change row, int seconds) {
        int life = HudLayout.clamp(seconds, 1, 30);
        return HudLayout.clamp((life * 20 + row.tick - tick + 1) * 255 / 20, 4, 255);
    }

    void timePacket(long gameTime, long now, int intervals) {
        if (!times.isEmpty() && (times.getLast().gameTime > gameTime || times.getLast().nanos >= now)) times.clear();
        times.addLast(new Time(gameTime, now));
        while (times.size() > 1 + HudLayout.clamp(intervals, 1, 30)) times.removeFirst();
        Time first = times.getFirst();
        tps = times.size() < 2 ? -1 : Math.min(20, (gameTime - first.gameTime) * (double) SECOND / (now - first.nanos));
    }

    void sound(String name, double x, double y, double z, float volume, boolean looping) {
        if (name == null || name.isEmpty()) return;
        String caption = LegacySubtitles.caption(name);
        if (caption == null) return;
        sounds.put(caption, new Sound(x, y, z, volume, looping));
        if (sounds.size() > 8) {
            String oldest = null;
            for (Map.Entry<String, Sound> sound : sounds.entrySet()) {
                if (oldest == null || sound.getValue().when < sounds.get(oldest).when) oldest = sound.getKey();
            }
            sounds.remove(oldest);
        }
    }

    static final class Change {
        final String name;
        final Object stack;
        final int delta, tick;
        Change(String name, Object stack, int delta, int tick) {
            this.name = name;
            this.stack = stack;
            this.delta = delta;
            this.tick = tick;
        }
    }

    private static final class Time {
        final long gameTime, nanos;
        Time(long gameTime, long nanos) { this.gameTime = gameTime; this.nanos = nanos; }
    }

    static final class Sound {
        final long when = System.nanoTime();
        private final double x, y, z, range;
        private final boolean looping;

        Sound(double x, double y, double z, float volume, boolean looping) {
            this.x = x;
            this.y = y;
            this.z = z;
            range = 16 * Math.max(1, volume);
            this.looping = looping;
        }

        boolean inRange(HudFrame f) {
            double dx = x - f.x, dy = y - f.eyeY, dz = z - f.z;
            return dx * dx + dy * dy + dz * dz < range * range;
        }

        int side(HudFrame f) {
            // Vanilla hides the arrow inside a 60-degree cone around the listener's forward vector.
            double dx = x - f.x, dy = y - f.eyeY, dz = z - f.z;
            double yaw = Math.toRadians(f.yaw), pitch = Math.toRadians(f.pitch);
            double sin = Math.sin(yaw), cos = Math.cos(yaw);
            double forward = (dz * cos - dx * sin) * Math.cos(pitch) - dy * Math.sin(pitch);
            if (forward > 0.5 * Math.sqrt(dx * dx + dy * dy + dz * dz)) return 0;
            double right = -dx * cos - dz * sin;
            return Math.abs(right) < 1e-8 ? 0 : (int) Math.signum(right);
        }

        int fade(int argb, long now) {
            long hold = looping ? SECOND / 2 : 0;
            double age = Math.max(0, now - when - hold) / (double) (3 * SECOND - hold);
            double brightness = 1 - Math.min(1, age) * 180 / 255;
            return (argb & 0xff000000) | (int) ((argb >> 16 & 255) * brightness) << 16
                    | (int) ((argb >> 8 & 255) * brightness) << 8 | (int) ((argb & 255) * brightness);
        }
    }
}
