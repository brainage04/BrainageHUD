package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.EnumClicksPerSecondFormat;
import io.github.brainage04.brainagehud.config.hud.custom.keystrokes.KeystrokesHudConfig;
import io.github.brainage04.brainagehud.event.ModClickEvents;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.CoreHudElement;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;

public class KeystrokesHud implements CoreHudElement<KeystrokesHudConfig> {
    private static final int KEY_SIZE = 20;
    private static final int SPACE_BAR_KEY_COUNT = 3;
    private static final double MOUSE_BUTTON_WIDTH_IN_KEYS = 1.5;

    private static final long KEY_TRANSITION_DURATION_NANOS = 100_000_000L;

    /**
     * The progress from which a lit key's text draws no drop shadow: the text fades to black, and
     * the shadow of black text is black too, which doubles every stroke.
     */
    private static final float HELD_SHADOW_OFF_PROGRESS = 0.5F;

    private record KeyStrokesItem(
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

    private static List<KeyStrokesItem> getKeyStrokesItems(final KeystrokesHudConfig settings) {
        final int keySize = KEY_SIZE;

        final int x1 = 0;
        int y1 = 0;

        final List<KeyStrokesItem> keystrokesList = new ArrayList<>(List.of());

        final int elementPadding = HudRendererLib.getPadding(settings.coreSettings);

        if (settings.showWasd) {
            keystrokesList.add(
                    new KeyStrokesItem(
                            Minecraft.getInstance().options.keyUp,
                            "W",
                            x1 + keySize + elementPadding,
                            y1,
                            keySize,
                            keySize));

            y1 += keySize + elementPadding;

            keystrokesList.add(
                    new KeyStrokesItem(
                            Minecraft.getInstance().options.keyLeft,
                            "A",
                            x1,
                            y1,
                            keySize,
                            keySize));
            keystrokesList.add(
                    new KeyStrokesItem(
                            Minecraft.getInstance().options.keyDown,
                            "S",
                            x1 + keySize + elementPadding,
                            y1,
                            keySize,
                            keySize));
            keystrokesList.add(
                    new KeyStrokesItem(
                            Minecraft.getInstance().options.keyRight,
                            "D",
                            x1 + (keySize + elementPadding) * 2,
                            y1,
                            keySize,
                            keySize));

            y1 += keySize + elementPadding;
        }

        if (settings.showSpace) {
            keystrokesList.add(
                    new KeyStrokesItem(
                            Minecraft.getInstance().options.keyJump,
                            "_____",
                            x1,
                            y1,
                            keySize * SPACE_BAR_KEY_COUNT + elementPadding * 2,
                            keySize));

            y1 += keySize + elementPadding;
        }

        if (settings.showMouseButtons) {
            keystrokesList.add(
                    new KeyStrokesItem(
                            Minecraft.getInstance().options.keyAttack,
                            "LMB",
                            x1,
                            y1,
                            (int)
                                    (keySize * MOUSE_BUTTON_WIDTH_IN_KEYS
                                            + (double) elementPadding / 2),
                            keySize));
            keystrokesList.add(
                    new KeyStrokesItem(
                            Minecraft.getInstance().options.keyUse,
                            "RMB",
                            x1
                                    + (int)
                                            (keySize * MOUSE_BUTTON_WIDTH_IN_KEYS
                                                    + (double) elementPadding / 2)
                                    + elementPadding,
                            y1,
                            (int)
                                    (keySize * MOUSE_BUTTON_WIDTH_IN_KEYS
                                            + (double) elementPadding / 2),
                            keySize));

            y1 += keySize + elementPadding;
        }

        if (settings.clicksPerSecondFormat != EnumClicksPerSecondFormat.NONE) {
            final String cpsString =
                    switch (settings.clicksPerSecondFormat) {
                        case LEFT_CLICK ->
                                "%d CPS".formatted(ModClickEvents.getAttackClicksPerSecond());
                        case RIGHT_CLICK ->
                                "%d CPS (R)".formatted(ModClickEvents.getUseClicksPerSecond());
                        case BOTH ->
                                "%d | %d CPS"
                                        .formatted(
                                                ModClickEvents.getAttackClicksPerSecond(),
                                                ModClickEvents.getUseClicksPerSecond());
                        default -> "";
                    };

            keystrokesList.add(
                    new KeyStrokesItem(
                            null,
                            cpsString,
                            x1,
                            y1,
                            keySize * SPACE_BAR_KEY_COUNT + elementPadding * 2,
                            keySize));
        }

        return keystrokesList;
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
        final List<KeyStrokesItem> keystrokesList = getKeyStrokesItems(settings);
        if (keystrokesList.isEmpty()) {
            return;
        }
        final int elementWidth = keystrokesList.getLast().x + keystrokesList.getLast().width;
        final int elementHeight = keystrokesList.getLast().y + keystrokesList.getLast().height;
        final CustomHudLayout.Origin origin =
                CustomHudLayout.place(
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
            drawContext.text(
                    renderer,
                    keyStrokesItem.name,
                    posX
                            + keyStrokesItem.x
                            + (keyStrokesItem.width / 2)
                            - (renderer.width(keyStrokesItem.name) / 2),
                    posY
                            + keyStrokesItem.y
                            + (keyStrokesItem.height / 2)
                            - (renderer.lineHeight / 2),
                    textColour,
                    textShadow);
        }
        this.keyTransitions.entrySet().removeIf(entry -> entry.getValue().lastSeenFrame != frame);
    }

    @Override
    public KeystrokesHudConfig getElementConfig() {
        return getConfig().keystrokesHudConfig;
    }
}
