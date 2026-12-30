package io.github.brainage04.brainagehud.legacy;

/** Coordinates in scaled GUI pixels. Stacks are native to the adapter that supplied them. */
public interface HudCanvas {
    int width(String text);
    int movementWidth(String label);
    void movementText(String label, int x, int y, int argb, boolean shadow);
    void fill(int x, int y, int w, int h, int argb);
    void button(String label, int x, int y, int width, boolean enabled, int mouseX, int mouseY);
    void text(String text, int x, int y, int argb, boolean shadow);
    void push(int x, int y, float scale);
    void pop();
    void item(Object stack, int x, int y);
    void effectIcon(int textureIndex, int x, int y);
}
