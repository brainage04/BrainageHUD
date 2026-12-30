package io.github.brainage04.brainagehud.legacy;

/** Key caps have their own spacing; the outside of the panel uses the shared inset. */
final class Keys {
    private static final int CAP = 21;
    private final float[] held = new float[7];
    private long last;
    private int gap, rowWidth, alpha;
    int rows;

    void measure(Panel p) {
        rows = (p.on("showWasd") ? 2 : 0) + (p.on("showSpace") ? 1 : 0) + (p.on("showMouseButtons") ? 1 : 0)
                + (p.string("clicksPerSecondFormat").equals("NONE") ? 0 : 1);
        if (rows == 0) return;
        gap = HudLayout.clamp(p.number("padding", "elementPadding"), 0, 16);
        rowWidth = CAP * 3 + 2 * gap;
        int extra = 2 * HudLayout.inset(p.padding);
        p.box(rowWidth + extra, rows * (CAP + gap) - gap + extra);
        alpha = HudLayout.backdropAlpha(p.value("keyBackdropOpacity")) << 24;
    }

    void draw(HudCanvas c, Panel p, HudFrame f, History history) {
        long now = System.nanoTime();
        float step = Math.min(1, (now - last) / 100_000_000f);
        last = now;
        int x = HudLayout.inset(p.padding), y = x, stride = CAP + gap;
        if (p.on("showWasd")) {
            cap(c, p, "W", x + stride, y, CAP, 0, f.forward, step);
            y += stride;
            cap(c, p, "A", x, y, CAP, 1, f.left, step);
            cap(c, p, "S", x + stride, y, CAP, 2, f.back, step);
            cap(c, p, "D", x + 2 * stride, y, CAP, 3, f.right, step);
            y += stride;
        }
        if (p.on("showSpace")) {
            cap(c, p, "_____", x, y, rowWidth, 4, f.jump, step);
            y += stride;
        }
        if (p.on("showMouseButtons")) {
            int left = (rowWidth - gap) / 2;
            cap(c, p, "LMB", x, y, left, 5, f.attack, step);
            cap(c, p, "RMB", x + left + gap, y, rowWidth - left - gap, 6, f.use, step);
            y += stride;
        }
        String format = p.string("clicksPerSecondFormat");
        if (format.equals("NONE")) return;
        String left = p.filled(Integer.toString(history.left.size()), "99");
        String right = p.filled(Integer.toString(history.right.size()), "99");
        String label = format.equals("BOTH") ? left + " | " + right + " CPS"
                : format.equals("RIGHT_CLICK") ? right + " CPS (R)" : left + " CPS";
        cap(c, p, label, x, y, rowWidth, -1, false, step);
    }

    private void cap(HudCanvas c, Panel p, String label, int x, int y, int width, int index, boolean down, float step) {
        float value = 0;
        if (index >= 0) {
            value = Math.max(0, Math.min(1, held[index] + (down ? step : -step)));
            held[index] = value;
        }
        c.fill(x, y, width, CAP, alpha | tint(p.colour, value));
        int growth = index < 0 && !p.spacing.equals("FILL") ? c.width(label.substring(1, label.indexOf(' '))) : 0;
        int tx = x + (width - c.width(label) + growth + 1) / 2 - growth;
        int ty = y + (CAP - 7) / 2;
        int colour = 0xff000000 | tint(p.colour, 1 - value);
        if (value >= 0.5f) c.text(label, tx, ty, colour, false);
        else p.drawText(c, label, tx, ty, colour);
    }

    private static int tint(int rgb, float factor) {
        return Math.round((rgb >> 16 & 255) * factor) << 16 | Math.round((rgb >> 8 & 255) * factor) << 8
                | Math.round((rgb & 255) * factor);
    }
}
