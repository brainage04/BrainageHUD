package io.github.brainage04.brainagehud.legacy;

/** Open water describes the pool; unlike modern loot tables neither legacy version requires it. */
public final class Fishing {
    public enum Layer { SOURCE, CLEAR, BLOCKED }
    public interface Pool { Layer at(int x, int y, int z); }

    private Fishing() {}

    /** Four uniform 5x5 layers, with no water above a clear layer. */
    public static boolean openWater(int x, int y, int z, Pool pool) {
        boolean clear = false;
        for (int dy = -1; dy <= 2; dy++) {
            Layer layer = pool.at(x, y + dy, z);
            if (layer == Layer.BLOCKED || (dy <= 0 && layer != Layer.SOURCE) || (clear && layer != Layer.CLEAR))
                return false;
            clear = layer == Layer.CLEAR;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if ((dx != 0 || dz != 0) && pool.at(x + dx, y + dy, z + dz) != layer) return false;
                }
            }
        }
        return true;
    }

    public static void catchInfo(HudFrame frame, boolean open, int luck, int lure) {
        // Forge FishingHooks rolls junk first, then treasure. Round half-point ties towards fish.
        int junk = HudLayout.clamp(20 - 5 * luck - 2 * lure, 0, 200) / 2;
        int treasure = HudLayout.clamp(5 + luck - lure, 0, 100 - junk);
        frame.fishing.add(open ? "Open water: yes" : "Open water: no");
        frame.fishing.add(treasure > 0 ? "Treasure: possible" : "Treasure: impossible");
        frame.fishing.add("Chances: Fish " + (100 - junk - treasure) + "%, Treasure " + treasure + "%, Junk " + junk + "%");
    }
}
