package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.EnumClicksPerSecondFormat;
import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.KeystrokesHudConfig;
import io.github.brainage04.brainagehud.event.ModClickEvents;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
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
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;

public class KeystrokesHud implements ICoreHudElement<KeystrokesHudConfig> {
    private static final int SPACE_BAR_KEY_COUNT = 3;
    private static final String WIDEST_CLICKS = "99";
    private static final double MOUSE_BUTTON_WIDTH_IN_KEYS = 1.5;

    private static final long KEY_TRANSITION_DURATION_NANOS = 100_000_000L;

    /**
     * The progress from which a lit key's text draws no drop shadow: the text fades to black, and
     * the shadow of black text is black too, which doubles every stroke.
     */
    private static final float HELD_SHADOW_OFF_PROGRESS = 0.5F;

    /**
     * The empty column after a label's last glyph: each glyph advances by its ink width plus one
     * ({@code BitmapProvider}), so {@code Font.width} is the ink and this column. The default
     * font's figure.
     */
    private static final int TRAILING_ADVANCE = 1;

    /**
     * The rows of a text line below a capital's ink: {@code Font.lineHeight} is 9 and a capital's
     * ink is 7 rows. The default font's figure.
     */
    private static final int SPARE_LINE_ROWS = 2;

    /**
     * A cap's side. A capital's ink is 5 columns by 7 rows, so an odd side leaves an even number of
     * spare pixels and centres it exactly. The space bar and the clicks row are odd wide at any
     * padding and carry labels with an odd ink width, so they centre exactly too. The mouse buttons
     * do at padding 3, the element's default ({@code
     * ConfigDefaults.KEYSTROKES_HUD_DEFAULT_KEY_PADDING}).
     */
    static final int KEY_SIZE = 21;

    record KeyStrokesItem(
            @Nullable KeyMapping key, String name, int x, int y, int width, int height) {}

    private static final class KeyTransition {
        private float progress;
        private boolean down;
        private long lastUpdateNanos;
        private long lastSeenFrame;

        private KeyTransition(final boolean down, final long nowNanos, final long frame) {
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
    static int leftButtonWidth(final int keySize, final int padding) {
        return (int) (keySize * MOUSE_BUTTON_WIDTH_IN_KEYS + (double) padding / 2);
    }

    /** Three caps and two gaps: the width of the space bar and the clicks row. */
    static int rowWidth(final int keySize, final int padding) {
        return keySize * SPACE_BAR_KEY_COUNT + padding * 2;
    }

    /** Where a label starts inside its cap: its ink, without the trailing advance, centred. */
    static int labelX(final int capWidth, final int labelWidth) {
        return Math.floorDiv(capWidth - (labelWidth - TRAILING_ADVANCE), 2);
    }

    /** Where a label's line starts inside its cap: the 7 rows of a capital's ink centred. */
    static int labelY(final int capHeight, final int lineHeight) {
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

    private static KeyMapping keyMapping(final String id) {
        final Options options = Minecraft.getInstance().options;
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

    private String clicksPerSecondText(final EnumClicksPerSecondFormat format) {
        return switch (format) {
            case LEFT_CLICK -> "%d CPS".formatted(this.shownAttackClicks);
            case RIGHT_CLICK -> "%d CPS (R)".formatted(this.shownUseClicks);
            case BOTH -> "%d | %d CPS".formatted(this.shownAttackClicks, this.shownUseClicks);
            default -> "";
        };
    }

    private final OncePerTick<List<KeyStrokesItem>> items =
            new OncePerTick<>(this::getKeyStrokesItems);
    private int shownAttackClicks;
    private int shownUseClicks;

    private List<KeyStrokesItem> getKeyStrokesItems() {
        final KeystrokesHudConfig settings = this.getElementConfig();
        final String cps =
                settings.clicksPerSecondFormat == EnumClicksPerSecondFormat.NONE
                        ? null
                        : this.clicksPerSecondText(settings.clicksPerSecondFormat);
        return layout(KeystrokesHud::keyMapping, settings, cps);
    }

    /**
     * The key caps, in the HUD's own coordinates: {@code keys} gives each id's key mapping, the
     * padding is the element's ({@link HudRendererLib#getPadding}), and a {@code null} {@code cps}
     * leaves the clicks row out. It reads nothing from the game.
     */
    static List<KeyStrokesItem> layout(
            final Function<String, KeyMapping> keys,
            final KeystrokesHudConfig settings,
            @Nullable final String cps) {
        final int elementPadding = HudRendererLib.getPadding(settings.coreSettings);
        final boolean showWasd = settings.showWasd;
        final boolean showSpace = settings.showSpace;
        final boolean showMouseButtons = settings.showMouseButtons;
        final int keySize = KEY_SIZE;

        final int x1 = 0;
        int y1 = 0;

        final List<KeyStrokesItem> keystrokesList = new ArrayList<>(List.of());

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

            keystrokesList.add(new KeyStrokesItem(keys.apply(LEFT), "A", x1, y1, keySize, keySize));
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
            final int leftButton = leftButtonWidth(keySize, elementPadding);
            keystrokesList.add(
                    new KeyStrokesItem(keys.apply(ATTACK), "LMB", x1, y1, leftButton, keySize));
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

    /** The row is as wide as its key, so it only needs number spacing for the leading zeros. */
    private static boolean fillsClicks(final KeystrokesHudConfig settings) {
        return HudRendererLib.getNumberSpacing(settings.coreSettings) == EnumNumberSpacing.FILL;
    }

    private static Component clicksLabel(final KeystrokesHudConfig settings, final String clicks) {
        final NumberLines lines = new NumberLines(settings.coreSettings);
        final NumberLines.Line line = lines.line("clicks");
        String gap = "";
        for (String word : clicks.split(" ")) {
            line.text(gap);
            if (fillsClicks(settings) && Character.isDigit(word.charAt(0))) {
                line.value(word, WIDEST_CLICKS);
            } else {
                line.text(word);
            }
            gap = " ";
        }
        return lines.build().getFirst();
    }

    private static float advanceTransition(
            final KeyTransition transition, final boolean down, final long nowNanos) {
        final long elapsedNanos = Math.max(0L, nowNanos - transition.lastUpdateNanos);
        final float amount = Math.min(1.0F, (float) elapsedNanos / KEY_TRANSITION_DURATION_NANOS);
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
    public void render(final GuiGraphicsExtractor drawContext, final DeltaTracker tickCounter) {
        final KeystrokesHudConfig settings = this.getElementConfig();
        final Minecraft minecraft = Minecraft.getInstance();
        final EnumClicksPerSecondFormat format = settings.clicksPerSecondFormat;
        final boolean showsBoth = format == EnumClicksPerSecondFormat.BOTH;
        final int attackClicks =
                showsBoth || format == EnumClicksPerSecondFormat.LEFT_CLICK
                        ? ModClickEvents.getAttackClicksPerSecond()
                        : 0;
        final int useClicks =
                showsBoth || format == EnumClicksPerSecondFormat.RIGHT_CLICK
                        ? ModClickEvents.getUseClicksPerSecond()
                        : 0;
        if (attackClicks != this.shownAttackClicks || useClicks != this.shownUseClicks) {
            this.shownAttackClicks = attackClicks;
            this.shownUseClicks = useClicks;
            this.items.expire();
        }
        final List<KeyStrokesItem> keystrokesList = this.items.get();
        if (keystrokesList.isEmpty()) {
            return;
        }
        final int elementWidth = keystrokesList.getLast().x + keystrokesList.getLast().width;
        final int elementHeight = keystrokesList.getLast().y + keystrokesList.getLast().height;
        final CustomHudLayout.Origin origin =
                placeWithSharedPadding(
                        drawContext, settings.coreSettings, elementWidth, elementHeight);
        final int posX = origin.x();
        final int posY = origin.y();

        final long frame = ++this.renderFrame;
        final long nowNanos = System.nanoTime();
        final int configuredTextColour = HudRendererLib.getTextColour(settings.coreSettings);
        final int keyBackdropAlpha = settings.keyBackdropOpacity;
        final Font renderer = minecraft.font;
        final boolean textShadows = HudRendererLib.getTextShadows(settings.coreSettings);
        for (KeyStrokesItem keyStrokesItem : keystrokesList) {
            int backdropColour = ARGB.color(keyBackdropAlpha, 0, 0, 0);
            int textColour = configuredTextColour;
            boolean textShadow = textShadows;
            if (keyStrokesItem.key != null) {
                final boolean down = keyStrokesItem.key.isDown();
                KeyTransition transition = this.keyTransitions.get(keyStrokesItem.key);
                if (transition == null) {
                    transition = new KeyTransition(down, nowNanos, frame);
                    this.keyTransitions.put(keyStrokesItem.key, transition);
                } else {
                    advanceTransition(transition, down, nowNanos);
                    transition.lastSeenFrame = frame;
                }

                final int pressedBackdropColour =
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
            final String name = keyStrokesItem.name;
            Component label = Component.literal(name);
            int growth = 0;
            if (keyStrokesItem.key == null) {
                label = clicksLabel(settings, name);
                if (!fillsClicks(settings)) {
                    // The clicks row is centred with a one-digit first number, and more digits
                    // grow to the left, so CPS stays in place.
                    growth = renderer.width(name.substring(1, name.indexOf(' ')));
                }
            }
            final int labelWidth = renderer.width(label) - growth;
            drawContext.text(
                    renderer,
                    label,
                    posX + keyStrokesItem.x + labelX(keyStrokesItem.width, labelWidth) - growth,
                    posY + keyStrokesItem.y + labelY(keyStrokesItem.height, renderer.lineHeight),
                    textColour,
                    textShadow);
        }
        this.keyTransitions.entrySet().removeIf(entry -> entry.getValue().lastSeenFrame != frame);
    }

    /** The element's own padding is the space between the keys, not the one around them. */
    private static CustomHudLayout.Origin placeWithSharedPadding(
            final GuiGraphicsExtractor drawContext,
            final CoreSettings settings,
            final int width,
            final int height) {
        final boolean hasOwnPadding = settings.elementOverrides.padding.enabled;
        settings.elementOverrides.padding.enabled = false;
        try {
            return CustomHudLayout.place(drawContext, settings, width, height);
        } finally {
            settings.elementOverrides.padding.enabled = hasOwnPadding;
        }
    }

    @Override
    public boolean movesAsRow() {
        return true;
    }

    @Override
    public KeystrokesHudConfig getElementConfig() {
        return getConfig().keystrokesHudConfig;
    }
}
