package io.github.brainage04.brainagehud.legacy;

import java.nio.DoubleBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Stock pre-1.9 parentheses extend one column further at the tips. Render on the GUI grid. */
public final class LegacyGlyphs {
    private static final DoubleBuffer PLANE = BufferUtils.createDoubleBuffer(4);

    // Only the finite movement labels and timezone contain parentheses.
    private final java.util.Map<String, String[]> labels = new java.util.HashMap<>();

    public void text(HudCanvas canvas, String label, int x, int y, int argb, boolean shadow) {
        for (String run : labels.computeIfAbsent(label, key -> key.split("(?=[()])|(?<=[()])"))) {
            int nativeWidth = canvas.width(run);
            int advance = run.length() == 1 ? HudLayout.stockAdvance(run.charAt(0), nativeWidth) : nativeWidth;
            if (advance == nativeWidth) canvas.text(run, x, y, argb, shadow);
            else draw(canvas, run, x, y, advance, argb, shadow);
            x += advance;
        }
    }

    private static void draw(HudCanvas canvas, String run, int x, int y, int advance, int colour, boolean shadow) {
        GL11.glPushAttrib(GL11.GL_TRANSFORM_BIT);
        try {
            if (shadow) {
                int dark = (colour & 0xff000000) | ((colour & 0xfcfcfc) >>> 2);
                drawColumn(canvas, run, x + 1, y + 1, advance, dark);
            }
            drawColumn(canvas, run, x, y, advance, colour);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void drawColumn(HudCanvas canvas, String run, int x, int y, int advance, int colour) {
        // Transform with the panel, unlike a framebuffer scissor. Preserve any enclosing clip.
        boolean opening = run.charAt(0) == '(';
        PLANE.clear();
        PLANE.put(opening ? -1 : 1).put(0).put(0).put(opening ? x + advance - 1 : -x);
        PLANE.flip();
        GL11.glClipPlane(GL11.GL_CLIP_PLANE0, PLANE);
        GL11.glEnable(GL11.GL_CLIP_PLANE0);
        canvas.text(run, opening ? x : x - 1, y, colour, false);
    }
}
