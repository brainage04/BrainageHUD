package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.ClicksPerSecondFormat;
import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.KeystrokesHudConfig;
import io.github.brainage04.brainagehud.event.ModClickEvents;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.CoreHudElement;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;

public class KeystrokesHud implements CoreHudElement<KeystrokesHudConfig> {
    private static final long KEY_TRANSITION_DURATION_NANOS = 100_000_000L;

    /**
     * The progress from which a lit key's text draws no drop shadow: the text fades to black, and
     * the shadow of black text is black too, which doubles every stroke.
     */
    private static final float HELD_SHADOW_OFF_PROGRESS = 0.5F;

    /**
     * The empty column after a label's last glyph: each glyph advances by its ink width plus one
     * ({@code BitmapProvider}), so {@code Font.width} is the ink and this column. The default font's
     * figure.
     */
    private static final int TRAILING_ADVANCE = 1;

    /**
     * The rows of a text line below a capital's ink: {@code Font.lineHeight} is 9 and a capital's ink
     * is 7 rows. The default font's figure.
     */
    private static final int SPARE_LINE_ROWS = 2;

    /**
     * A cap's side. A capital's ink is 5 columns by 7 rows, so an odd side leaves an even number of
     * spare pixels and centres it exactly. The space bar and the clicks row are odd wide at any padding
     * and carry labels with an odd ink width, so they centre exactly too. The mouse buttons do at
     * padding 3, the element's default ({@code KeystrokesHudConfig.DEFAULT_KEY_PADDING}).
     */
    static final int KEY_SIZE = 21;

    record KeyStrokesItem(
            @Nullable KeyMapping key, String name, int x, int y, int width, int height) {}

    private static final class KeyTransition {
        private float progress;
        private boolean down;
        private long lastUpdateNanos;
        private long lastSeenFrame;

        private KeyTransition(boolean down, long nowNanos, long frame) {
            this.progress = down ? 1.0F : 0.0F;
            this.down = down;
            this.lastUpdateNanos = nowNanos;
            this.lastSeenFrame = frame;
        }
    }

    private final IdentityHashMap<KeyMapping, KeyTransition> keyTransitions =
            new IdentityHashMap<>();
    private long renderFrame;

    /** The left mouse button's width: one and a half caps and half the gap. */
    static int leftButtonWidth(int keySize, int padding) {
        return (int) (keySize * 1.5 + (double) padding / 2);
    }

    /** Three caps and two gaps: the width of the space bar and the clicks row. */
    static int rowWidth(int keySize, int padding) {
        return keySize * 3 + padding * 2;
    }

    /** Where a label starts inside its cap: its ink, without the trailing advance, centred. */
    static int labelX(int capWidth, int labelWidth) {
        return Math.floorDiv(capWidth - (labelWidth - TRAILING_ADVANCE), 2);
    }

    /** Where a label's line starts inside its cap: the 7 rows of a capital's ink centred. */
    static int labelY(int capHeight, int lineHeight) {
        return Math.floorDiv(capHeight - (lineHeight - SPARE_LINE_ROWS), 2);
    }

    /** The key ids {@link #layout} asks its lookup for. */
    static final String UP = "up";

    static final String LEFT = "left";
    static final String DOWN = "down";
    static final String RIGHT = "right";
    static final String JUMP = "jump";
    static final String ATTACK = "attack";
    static final String USE = "use";

    private static KeyMapping keyMapping(String id) {
        Options options = Minecraft.getInstance().options;
        return switch (id) {
            case UP -> options.keyUp;
            case LEFT -> options.keyLeft;
            case DOWN -> options.keyDown;
            case RIGHT -> options.keyRight;
            case JUMP -> options.keyJump;
            case ATTACK -> options.keyAttack;
            case USE -> options.keyUse;
            default -> throw new IllegalArgumentException(id);
        };
    }

    private static String clicksPerSecondText(ClicksPerSecondFormat format) {
        return switch (format) {
            case LEFT_CLICK -> "%d CPS".formatted(ModClickEvents.getAttackClicksPerSecond());
            case RIGHT_CLICK -> "%d CPS (R)".formatted(ModClickEvents.getUseClicksPerSecond());
            case BOTH ->
                    "%d | %d CPS"
                            .formatted(
                                    ModClickEvents.getAttackClicksPerSecond(),
                                    ModClickEvents.getUseClicksPerSecond());
            default -> "";
        };
    }

    private static List<KeyStrokesItem> getKeyStrokesItems(KeystrokesHudConfig settings) {
        String cps =
                settings.clicksPerSecondFormat == ClicksPerSecondFormat.NONE
                        ? null
                        : clicksPerSecondText(settings.clicksPerSecondFormat);
        return layout(KeystrokesHud::keyMapping, settings, cps);
    }

    /**
     * The key caps, in the HUD's own coordinates: {@code keys} gives each id's key mapping, the
     * padding is the element's ({@link HudRendererLib#getPadding}), and a {@code null} {@code cps}
     * leaves the clicks row out. It reads nothing from the game.
     */
    static List<KeyStrokesItem> layout(
            Function<String, KeyMapping> keys, KeystrokesHudConfig settings, @Nullable String cps) {
        int elementPadding = HudRendererLib.getPadding(settings.coreSettings);
        boolean showWasd = settings.showWasd;
        boolean showSpace = settings.showSpace;
        boolean showMouseButtons = settings.showMouseButtons;
        int keySize = KEY_SIZE;

        int x1 = 0;
        int y1 = 0;

        List<KeyStrokesItem> keystrokesList = new ArrayList<>(List.of());

        if (showWasd) {
            keystrokesList.add(
                    new KeyStrokesItem(
                            keys.apply(UP),
                            "W",
                            x1 + keySize + elementPadding,
                            y1,
                            keySize,
                            keySize));

            y1 += keySize + elementPadding;

            keystrokesList.add(
                    new KeyStrokesItem(
                            keys.apply(LEFT),
                            "A",
                            x1,
                            y1,
                            keySize,
                            keySize));
            keystrokesList.add(
                    new KeyStrokesItem(
                            keys.apply(DOWN),
                            "S",
                            x1 + keySize + elementPadding,
                            y1,
                            keySize,
                            keySize));
            keystrokesList.add(
                    new KeyStrokesItem(
                            keys.apply(RIGHT),
                            "D",
                            x1 + (keySize + elementPadding) * 2,
                            y1,
                            keySize,
                            keySize));

            y1 += keySize + elementPadding;
        }

        if (showSpace) {
            keystrokesList.add(
                    new KeyStrokesItem(
                            keys.apply(JUMP),
                            "_____",
                            x1,
                            y1,
                            rowWidth(keySize, elementPadding),
                            keySize));

            y1 += keySize + elementPadding;
        }

        if (showMouseButtons) {
            int leftButton = leftButtonWidth(keySize, elementPadding);
            keystrokesList.add(
                    new KeyStrokesItem(
                            keys.apply(ATTACK),
                            "LMB",
                            x1,
                            y1,
                            leftButton,
                            keySize));
            keystrokesList.add(
                    new KeyStrokesItem(
                            keys.apply(USE),
                            "RMB",
                            x1 + leftButton + elementPadding,
                            y1,
                            rowWidth(keySize, elementPadding) - leftButton - elementPadding,
                            keySize));

            y1 += keySize + elementPadding;
        }

        if (cps != null) {
            keystrokesList.add(
                    new KeyStrokesItem(
                            null, cps, x1, y1, rowWidth(keySize, elementPadding), keySize));
        }

        return keystrokesList;
    }


    private static float advanceTransition(KeyTransition transition, boolean down, long nowNanos) {
        long elapsedNanos = Math.max(0L, nowNanos - transition.lastUpdateNanos);
        float amount = Math.min(1.0F, (float) elapsedNanos / KEY_TRANSITION_DURATION_NANOS);
        if (transition.down) {
            transition.progress = Math.min(1.0F, transition.progress + amount);
        } else {
            transition.progress = Math.max(0.0F, transition.progress - amount);
        }
        transition.down = down;
        transition.lastUpdateNanos = nowNanos;
        return transition.progress;
    }

    @Override
    public void render(GuiGraphicsExtractor drawContext, DeltaTracker tickCounter) {
        KeystrokesHudConfig settings = getElementConfig();
        Minecraft minecraft = Minecraft.getInstance();
        List<KeyStrokesItem> keystrokesList = getKeyStrokesItems(settings);
        if (keystrokesList.isEmpty()) return;
        int elementWidth = keystrokesList.getLast().x + keystrokesList.getLast().width;
        int elementHeight = keystrokesList.getLast().y + keystrokesList.getLast().height;
        CustomHudLayout.Origin origin =
                CustomHudLayout.place(
                        drawContext, settings.coreSettings, elementWidth, elementHeight);
        int posX = origin.x();
        int posY = origin.y();

        long frame = ++renderFrame;
        long nowNanos = System.nanoTime();
        int configuredTextColour = HudRendererLib.getTextColour(settings.coreSettings);
        int keyBackdropAlpha = settings.keyBackdropOpacity;
        Font renderer = minecraft.font;
        boolean textShadows = HudRendererLib.getTextShadows(settings.coreSettings);
        for (KeyStrokesItem keyStrokesItem : keystrokesList) {
            int backdropColour = ARGB.color(keyBackdropAlpha, 0, 0, 0);
            int textColour = configuredTextColour;
            boolean textShadow = textShadows;
            if (keyStrokesItem.key != null) {
                boolean down = keyStrokesItem.key.isDown();
                KeyTransition transition = keyTransitions.get(keyStrokesItem.key);
                if (transition == null) {
                    transition = new KeyTransition(down, nowNanos, frame);
                    keyTransitions.put(keyStrokesItem.key, transition);
                } else {
                    advanceTransition(transition, down, nowNanos);
                    transition.lastSeenFrame = frame;
                }

                int pressedBackdropColour =
                        ARGB.color(
                                keyBackdropAlpha,
                                ARGB.red(configuredTextColour),
                                ARGB.green(configuredTextColour),
                                ARGB.blue(configuredTextColour));
                backdropColour =
                        ARGB.srgbLerp(transition.progress, backdropColour, pressedBackdropColour);
                textColour =
                        ARGB.srgbLerp(transition.progress, configuredTextColour, ARGB.opaque(0));
                textShadow = textShadows && transition.progress < HELD_SHADOW_OFF_PROGRESS;
            }

            drawContext.fill(
                    posX + keyStrokesItem.x,
                    posY + keyStrokesItem.y,
                    posX + keyStrokesItem.x + keyStrokesItem.width,
                    posY + keyStrokesItem.y + keyStrokesItem.height,
                    backdropColour);
            drawContext.text(
                    renderer,
                    keyStrokesItem.name,
                    posX
                            + keyStrokesItem.x
                            + labelX(keyStrokesItem.width, renderer.width(keyStrokesItem.name)),
                    posY
                            + keyStrokesItem.y
                            + labelY(keyStrokesItem.height, renderer.lineHeight),
                    textColour,
                    textShadow);
        }
        keyTransitions.entrySet().removeIf(entry -> entry.getValue().lastSeenFrame != frame);
    }

    @Override
    public KeystrokesHudConfig getElementConfig() {
        return getConfig().keystrokesHudConfig;
    }
}
