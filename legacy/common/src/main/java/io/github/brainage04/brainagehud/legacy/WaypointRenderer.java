package io.github.brainage04.brainagehud.legacy;

/** World-space rendering belongs to the client adapter, not the scaled GUI projection. */
public interface WaypointRenderer {
    void draw(int x, int y, int z, int rgb, String name, boolean beam, boolean marker,
              boolean label, boolean alwaysShowName, float labelScale);
}
