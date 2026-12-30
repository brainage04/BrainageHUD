import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** Standalone check: java tools/HudParity.java <evidence root> <reference folder> <other folders...> */
public final class HudParity {
    private static final List<String> STATES = List.of(
            "standing", "walking", "sprinting", "sneaking", "sprint-toggled", "sneak-toggled");
    private static final int WIDTH = 1920, HEIGHT = 1080, SCALE = 3;
    // The movement-only fixture uses the bottom-left anchor on a grass plain. Leave room for
    // the longest label plus a displaced panel; don't silently re-centre a shifted capture.
    private static final int W = 150 * SCALE, H = 26 * SCALE;

    private static BufferedImage crop(Path source) throws IOException {
        BufferedImage image = ImageIO.read(source.toFile());
        if (image == null || image.getWidth() != WIDTH || image.getHeight() != HEIGHT) {
            throw new IOException(source + ": expected native 1920×1080, no rescaling");
        }
        return image.getSubimage(0, HEIGHT - H, W, H);
    }

    private static boolean ink(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        int low = Math.min(r, Math.min(g, b));
        return low >= 140 && Math.max(r, Math.max(g, b)) - low <= 8;
    }

    private static int delta(int a, int b) {
        return Math.max(Math.abs((a & 255) - (b & 255)), Math.max(
                Math.abs((a >> 8 & 255) - (b >> 8 & 255)),
                Math.abs((a >> 16 & 255) - (b >> 16 & 255))));
    }

    private static boolean compare(BufferedImage baseline, BufferedImage current,
                                   BufferedImage diff, String name, List<String> report) {
        int changed = 0, missed = 0, union = 0, tint = 0;
        Rectangle a = new Rectangle(), b = new Rectangle();
        boolean firstA = true, firstB = true;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int source = baseline.getRGB(x, y), candidate = current.getRGB(x, y);
                boolean old = ink(source), actual = ink(candidate);
                if (old) { if (firstA) a.setLocation(x,y); a.add(x,y); firstA = false; }
                if (actual) { if (firstB) b.setLocation(x,y); b.add(x,y); firstB = false; }
                int distance = delta(source, candidate);
                if (distance > 0) changed++;
                if (old || actual) union++;
                if (old != actual) missed++;
                if (old && actual && distance > 4) tint++;
                diff.setRGB(x, y, old != actual ? 0xff395c : old && distance > 4 ? 0xffae41
                        : old ? 0xbacbd4 : distance > 0 ? 0x233242 : 0x0e1923);
            }
        }
        boolean present = !firstA && !firstB && a.height >= 5*SCALE && b.height >= 5*SCALE;
        boolean ok = present && a.equals(b) && missed == 0 && tint == 0;
        report.add(String.join("\t", name, ok ? "match" : present ? "different" : "missing text",
                String.valueOf(b.x-a.x), String.valueOf(b.y-a.y), String.valueOf(b.width-a.width),
                String.valueOf(b.height-a.height), String.valueOf(missed), String.valueOf(union),
                String.valueOf(tint), String.valueOf(changed)));
        return ok;
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 3) throw new IllegalArgumentException("Supply an evidence root, reference and at least one candidate");
        Path root = Path.of(args[0]);
        var report = new ArrayList<String>();
        report.add("target\tframe\ttext\tdx\tdy\tdWidth\tdHeight\tinkMismatch\tinkUnion\ttintMismatch\trawChanged");
        var frames = new ArrayList<>(STATES.stream().map(name -> name + ".png").toList());
        // Optional film frames must be aligned by named event and relative tick, not wall time.
        Path reference = root.resolve(args[1]);
        if (Files.isDirectory(reference.resolve("frames"))) {
            try (var paths = Files.walk(reference.resolve("frames"))) {
                paths.filter(p -> p.toString().endsWith(".png")).sorted()
                        .forEach(p -> frames.add(reference.relativize(p).toString()));
            }
        }
        int failures = 0;
        for (int i = 2; i < args.length; i++) {
            Path candidate = root.resolve(args[i]);
            BufferedImage sheet = new BufferedImage(3*W, STATES.size()*(H+24), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            try {
                int line = 0;
                for (String frame : frames) {
                    if (!Files.isRegularFile(candidate.resolve(frame))) {
                        report.add(args[i]+"\t"+frame+"\tmissing capture");
                        failures++;
                        continue;
                    }
                    var base = crop(reference.resolve(frame));
                    var actual = crop(candidate.resolve(frame));
                    var diff = new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
                    if (!compare(base, actual, diff, args[i]+"\t"+frame, report)) failures++;
                    if (line < STATES.size() && !frame.startsWith("frames/")) {
                        int top = line++*(H+24);
                        g.setColor(Color.WHITE);
                        g.drawString(frame+" · "+args[1], 8, top+16);
                        g.drawString(args[i], W+8, top+16);
                        g.drawString("Ink difference · red: shape, amber: colour", 2*W+8, top+16);
                        g.drawImage(base,0,top+24,null);
                        g.drawImage(actual,W,top+24,null);
                        g.drawImage(diff,2*W,top+24,null);
                    }
                }
            } finally { g.dispose(); }
            ImageIO.write(sheet,"png",root.resolve("comparison-"+candidate.getFileName()+".png").toFile());
        }
        Files.write(root.resolve("comparison.tsv"), report);
        System.out.printf("%d comparisons, %d failed. See comparison.tsv for raw pixel counts and text drift.%n", report.size()-1, failures);
        if (failures != 0) System.exit(1);
    }
}
