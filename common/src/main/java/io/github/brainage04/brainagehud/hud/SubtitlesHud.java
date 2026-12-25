package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import com.mojang.blaze3d.audio.ListenerTransform;
import io.github.brainage04.brainagehud.config.hud.basic.SubtitlesHudConfig;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import io.github.brainage04.hudrendererlib.util.LayerInfo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Shows the game's subtitles in place of its own overlay ({@code SubtitleOverlayMixin}), with the
 * same sounds, arrows and fading. They grow from their place into the free room, and the oldest
 * ones make way for a count when there are too many.
 */
public class SubtitlesHud implements ICoreHudElement<SubtitlesHudConfig>, SoundEventListener {
    /** They come and go, so they make no other element go. */
    private static final int LEAVE_OUT_ORDER = 5;

    // SubtitleOverlay.java:22-23, 82 and 144-155 (26.3)
    private static final long LOOPING_FULL_BRIGHTNESS_MILLIS = 500L;
    private static final long DISPLAY_MILLIS = 3000L;
    private static final double IN_VIEW = 0.5;
    private static final float BRIGHTEST = 255.0F;
    private static final float DARKEST = 75.0F;

    private static final FormattedCharSequence LEFT_ARROW =
            Component.literal("<").getVisualOrderText();
    private static final FormattedCharSequence RIGHT_ARROW =
            Component.literal(">").getVisualOrderText();

    // Hud.java:447, 575 and 637 (26.3): the crosshair, and from the hotbar up to the item's name
    private static final int CROSSHAIR_SIZE = 15;
    private static final int HOTBAR_WIDTH = 182;
    private static final int HOTBAR_HEIGHT = 59;

    /**
     * The layout only gives the element a place to start from. Without a width that is also there
     * where the lists touch the armour.
     */
    private static final int LEAST_WIDTH = 0;

    /** Shown while the element editor is open, so that the element keeps still there. */
    private static final Subtitle PREVIEW =
            new Subtitle(Component.translatable("subtitles.entity.cow.ambient"), -1);

    private final List<Subtitle> subtitles = new ArrayList<>();
    private final List<Subtitle> shown = new ArrayList<>();
    private final List<ElementCorners> neighbours = new ArrayList<>();

    /** The first of the neighbours are boxes like this one, and would seem to be one with it. */
    private int boxCount;

    private boolean isListening;

    /** Whether this element shows the subtitles instead of the game. */
    public static boolean isActive() {
        return getConfig().subtitlesHudConfig.coreSettings.enabled
                && Minecraft.getInstance().options.showSubtitles().get();
    }

    public void tick(final Minecraft minecraft) {
        switchOnOnce(minecraft);
        this.listen(minecraft);
    }

    private static void switchOnOnce(final Minecraft minecraft) {
        final SubtitlesHudConfig config = getConfig().subtitlesHudConfig;
        if (config.hasSwitchedSubtitlesOn) {
            return;
        }
        config.hasSwitchedSubtitlesOn = true;
        ConfigUtils.saveConfig();
        minecraft.options.showSubtitles().set(true);
        minecraft.options.save();
    }

    private void listen(final Minecraft minecraft) {
        final boolean isActive = isActive();
        if (isActive == this.isListening) {
            return;
        }
        if (isActive) {
            minecraft.getSoundManager().addListener(this);
        } else {
            minecraft.getSoundManager().removeListener(this);
            this.subtitles.clear();
        }
        this.isListening = isActive;
    }

    @Override
    public void onPlaySound(
            final SoundInstance sound, final WeighedSoundEvents soundEvent, final float range) {
        final Component text = soundEvent.getSubtitle();
        if (text == null) {
            return;
        }
        final Vec3 location = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        for (Subtitle subtitle : this.subtitles) {
            if (subtitle.text.equals(text)) {
                subtitle.play(location);
                return;
            }
        }
        final Subtitle subtitle = new Subtitle(text, range, sound.isLooping());
        subtitle.play(location);
        this.subtitles.add(subtitle);
    }

    @Override
    public void render(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
        final Minecraft minecraft = Minecraft.getInstance();
        this.listen(minecraft);
        this.collect(minecraft);
        if (minecraft.gui.screen() instanceof HudElementEditor) {
            this.shown.clear();
            this.shown.add(PREVIEW);
        }
        final CoreSettings settings = this.getElementConfig().coreSettings;
        if (this.shown.isEmpty()) {
            HudRenderer.hide(settings);
            return;
        }
        final Font font = minecraft.font;
        final ElementCorners place =
                HudRenderer.place(settings, LEAST_WIDTH, HudSpace.boxHeight(settings, 1));
        if (settings.hasNoRoom) {
            return;
        }
        final int heard = this.shown.size();
        final ElementCorners box = this.fit(font, settings, place, heard);
        HudRenderer.setGrownBounds(settings, box);
        if (!this.shown.isEmpty()) {
            this.draw(graphics, font, settings, box, heard - this.shown.size());
        }
    }

    /** What can be heard now, in the order in which it was first heard. */
    private void collect(final Minecraft minecraft) {
        this.shown.clear();
        if (!this.isListening) {
            return;
        }
        final ListenerTransform listener = minecraft.getSoundManager().getListenerTransform();
        final double displayTime = minecraft.options.notificationDisplayTime().get();
        final long now = Util.getMillis();
        for (int i = this.subtitles.size() - 1; i >= 0; i--) {
            final Subtitle subtitle = this.subtitles.get(i);
            if (!subtitle.isHeard(now, displayTime)) {
                this.subtitles.remove(i);
            } else if (subtitle.update(listener, now, displayTime)) {
                this.shown.addFirst(subtitle);
            }
        }
    }

    /** Leaves the newest subtitles that have room, and returns the box around them. */
    private ElementCorners fit(
            final Font font,
            final CoreSettings settings,
            final ElementCorners place,
            final int heard) {
        this.collectNeighbours(settings);
        while (true) {
            final int leftOut = heard - this.shown.size();
            int textWidth = leftOut == 0 ? 0 : font.width(HudSpace.leftOut(leftOut));
            for (Subtitle subtitle : this.shown) {
                textWidth = Math.max(textWidth, font.width(subtitle.text));
            }
            final int rows = this.shown.size() + (leftOut == 0 ? 0 : 1);
            final ElementCorners box =
                    this.grow(
                            settings,
                            place,
                            textWidth + arrowWidth(font) * 2 + HudRenderer.textPadding(settings),
                            HudSpace.boxHeight(settings, rows));
            if (this.isFree(box)) {
                return box;
            }
            Subtitle oldest = this.shown.getFirst();
            for (Subtitle subtitle : this.shown) {
                if (subtitle.lastPlayed < oldest.lastPlayed) {
                    oldest = subtitle;
                }
            }
            this.shown.remove(oldest);
            if (this.shown.isEmpty()) {
                return new ElementCorners();
            }
        }
    }

    private void collectNeighbours(final CoreSettings settings) {
        HudSpace.collectNeighbours(settings, this.neighbours);
        this.boxCount = this.neighbours.size();
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        this.neighbours.add(
                new ElementCorners(
                        (width - HOTBAR_WIDTH) / 2,
                        height - HOTBAR_HEIGHT,
                        (width + HOTBAR_WIDTH) / 2,
                        height));
        if (Minecraft.getInstance().gui.screen() instanceof HudElementEditor editor) {
            for (var child : editor.children()) {
                if (child instanceof AbstractWidget button) {
                    this.neighbours.add(
                            new ElementCorners(
                                    button.getX(),
                                    button.getY(),
                                    button.getRight(),
                                    button.getBottom()));
                }
            }
        }
        final int margin = HudSpace.screenMargin();
        final int crosshairLeft = (width - CROSSHAIR_SIZE) / 2;
        final int crosshairTop = (height - CROSSHAIR_SIZE) / 2;
        this.neighbours.add(
                new ElementCorners(
                        crosshairLeft - margin,
                        crosshairTop - margin,
                        crosshairLeft + CROSSHAIR_SIZE + margin,
                        crosshairTop + CROSSHAIR_SIZE + margin));
    }

    /**
     * A box of this size at the element's place. Beside a stack at the bottom, the layout puts it
     * level with the top of its neighbour, and it goes down from there as far as it can.
     */
    private ElementCorners grow(
            final CoreSettings settings,
            final ElementCorners place,
            final int width,
            final int height) {
        final EnumElementAnchor anchor = settings.drawnAnchor();
        final int left =
                place.left
                        + anchor.offsetX(place.right - place.left - width)
                        + this.gapBeside(place, anchor);
        final int bottom =
                anchor.isBottom()
                        ? this.lowestBottom(place, left, left + width)
                        : place.top + anchor.offsetY(place.bottom - place.top - height) + height;
        return new ElementCorners(left, bottom - height, left + width, bottom);
    }

    /** How far the box moves away from the one that the layout puts it against. */
    private int gapBeside(final ElementCorners place, final EnumElementAnchor anchor) {
        for (int i = 0; i < this.boxCount; i++) {
            final ElementCorners other = this.neighbours.get(i);
            if (other.top <= place.top && place.top < other.bottom) {
                if (anchor.isRight() && other.left == place.right) {
                    return -HudSpace.screenMargin();
                }
                if (anchor.isLeft() && other.right == place.left) {
                    return HudSpace.screenMargin();
                }
            }
        }
        return 0;
    }

    private int lowestBottom(final ElementCorners place, final int left, final int right) {
        int bottom = place.bottom;
        for (ElementCorners other : this.neighbours) {
            final boolean isBeside = other.left == place.right || other.right == place.left;
            if (isBeside && other.top == place.top) {
                bottom = Math.max(bottom, other.bottom);
            }
        }
        final int rowHeight = place.bottom - place.top;
        boolean hasMoved = true;
        while (hasMoved) {
            hasMoved = false;
            for (int i = 0; i < this.neighbours.size(); i++) {
                if (this.isNear(i, left, bottom - rowHeight, right, bottom)) {
                    bottom = this.neighbours.get(i).top - this.gapTo(i);
                    hasMoved = true;
                }
            }
        }
        return bottom;
    }

    private boolean isFree(final ElementCorners box) {
        final int margin = HudSpace.screenMargin();
        if (box.left < margin
                || box.top < margin
                || box.right > HudRenderer.getScaledWidth()
                || box.bottom > HudRenderer.getScaledHeight()) {
            return false;
        }
        for (int i = 0; i < this.neighbours.size(); i++) {
            if (this.isNear(i, box.left, box.top, box.right, box.bottom)) {
                return false;
            }
        }
        return true;
    }

    private int gapTo(final int neighbour) {
        return neighbour < this.boxCount ? HudSpace.screenMargin() : 0;
    }

    private boolean isNear(
            final int neighbour, final int left, final int top, final int right, final int bottom) {
        final ElementCorners other = this.neighbours.get(neighbour);
        final int gap = this.gapTo(neighbour);
        return other.right > other.left
                && other.bottom > other.top
                && other.left - gap < right
                && left < other.right + gap
                && other.top - gap < bottom
                && top < other.bottom + gap;
    }

    private void draw(
            final GuiGraphicsExtractor graphics,
            final Font font,
            final CoreSettings settings,
            final ElementCorners box,
            final int leftOut) {
        HudRenderer.renderBackdrop(graphics, box, settings);
        final int padding = HudRenderer.boxPadding(settings);
        final int left = box.left + padding;
        final int right = box.right - padding + HudRenderer.EMPTY_COLUMNS;
        final int rowHeight = font.lineHeight + HudRendererLib.getPadding(settings);
        final int colour = HudRendererLib.getTextColour(settings);
        int y = box.top + padding;
        if (leftOut > 0) {
            drawText(graphics, font, settings, HudSpace.leftOut(leftOut), left, right, y, colour);
            y += rowHeight;
        }
        for (Subtitle subtitle : this.shown) {
            final int faded = ARGB.scaleRGB(colour, subtitle.brightness);
            if (subtitle.side < 0) {
                HudRenderer.drawText(graphics, font, LEFT_ARROW, left, y, faded, settings);
            } else if (subtitle.side > 0) {
                final int x = right - font.width(RIGHT_ARROW);
                HudRenderer.drawText(graphics, font, RIGHT_ARROW, x, y, faded, settings);
            }
            drawText(graphics, font, settings, subtitle.text, left, right, y, faded);
            y += rowHeight;
        }
    }

    /** The arrows keep their room, so that turning around moves no text. */
    private static void drawText(
            final GuiGraphicsExtractor graphics,
            final Font font,
            final CoreSettings settings,
            final Component text,
            final int left,
            final int right,
            final int y,
            final int colour) {
        final int arrow = arrowWidth(font);
        final int x =
                HudRenderer.alignContentX(
                        settings, left + arrow, right - left - arrow * 2, font.width(text));
        HudRenderer.drawText(graphics, font, text.getVisualOrderText(), x, y, colour, settings);
    }

    private static int arrowWidth(final Font font) {
        return font.width(RIGHT_ARROW) + font.width(" ");
    }

    @Override
    public LayerInfo getLayerInfo() {
        return new LayerInfo(EnumVanillaHudLayer.SUBTITLES, true);
    }

    @Override
    public boolean keepsOwnWidth() {
        return true;
    }

    @Override
    public int leaveOutOrder() {
        return LEAVE_OUT_ORDER;
    }

    @Override
    public SubtitlesHudConfig getElementConfig() {
        return getConfig().subtitlesHudConfig;
    }

    private record Played(Vec3 location, long time) {}

    /** The sounds of one text, and how it is drawn in this frame. */
    private static final class Subtitle {
        private final Component text;
        private final float range;
        private final boolean isLooping;
        private final List<Played> played = new ArrayList<>();
        private float brightness = 1.0F;

        /** Below 0 when the sound is on the left, and above 0 when it is on the right. */
        private int side;

        private long lastPlayed;

        private Subtitle(final Component text, final float range, final boolean isLooping) {
            this.text = text;
            this.range = range;
            this.isLooping = isLooping;
        }

        private Subtitle(final Component text, final int side) {
            this(text, Float.POSITIVE_INFINITY, false);
            this.side = side;
        }

        private void play(final Vec3 location) {
            this.played.removeIf(sound -> location.equals(sound.location));
            this.played.add(new Played(location, Util.getMillis()));
        }

        private boolean isHeard(final long now, final double displayTime) {
            for (int i = this.played.size() - 1; i >= 0; i--) {
                if (now - this.played.get(i).time > DISPLAY_MILLIS * displayTime) {
                    this.played.remove(i);
                }
            }
            return !this.played.isEmpty();
        }

        /** Returns false when every sound is out of range. */
        private boolean update(
                final ListenerTransform listener, final long now, final double displayTime) {
            final Vec3 position = listener.position();
            final Played sound = this.newestInRange(position);
            if (sound == null) {
                return false;
            }
            this.lastPlayed = sound.time;
            final Vec3 direction = sound.location.subtract(position).normalize();
            this.side =
                    listener.forward().dot(direction) > IN_VIEW
                            ? 0
                            : (int) Math.signum(listener.right().dot(direction));
            final long fullBrightness = this.isLooping ? LOOPING_FULL_BRIGHTNESS_MILLIS : 0L;
            final float age =
                    Math.max(0L, now - sound.time - fullBrightness)
                            / (float) ((DISPLAY_MILLIS - fullBrightness) * displayTime);
            this.brightness = Mth.clampedLerp(age, BRIGHTEST, DARKEST) / BRIGHTEST;
            return true;
        }

        private @Nullable Played newestInRange(final Vec3 position) {
            Played newest = null;
            for (Played sound : this.played) {
                final boolean isInRange =
                        Float.isInfinite(this.range)
                                || sound.location.closerThan(position, this.range);
                if (isInRange && (newest == null || sound.time >= newest.time)) {
                    newest = sound;
                }
            }
            return newest;
        }
    }
}
