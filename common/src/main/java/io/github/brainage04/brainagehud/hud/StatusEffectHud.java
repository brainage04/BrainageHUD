package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import com.google.common.collect.Ordering;
import io.github.brainage04.brainagehud.config.hud.basic.StatusEffectHudConfig;
import io.github.brainage04.brainagehud.shared.CaptureInputs;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.jetbrains.annotations.Nullable;

public class StatusEffectHud implements ICoreHudElement<StatusEffectHudConfig> {
    /**
     * The vanilla effect sprite's size: exactly two text lines, so the name and time left span the
     * icon.
     */
    private static final int ICON_SIZE = 18;

    private static final int ICON_TEXT_GAP = 4;
    private static final int MAX_TRANSLATED_AMPLIFIER = 9;
    private static final int SECONDS_PER_MINUTE = 60;
    private static final int SECONDS_PER_HOUR = SECONDS_PER_MINUTE * SECONDS_PER_MINUTE;

    private static final int ICON_TEXT_OFFSET = ICON_SIZE + ICON_TEXT_GAP;
    private static final String WIDEST_DURATION = "9:59:59";

    /**
     * The sprite's art sits a pixel low in its 18x18 frame, so drawing it this much higher centres
     * the art on the text.
     */
    private static final int ICON_RAISE = 1;

    /** Without icons: an effect, and the count of the others. */
    private static final int LEAST_LINES = 2;

    /** The heights of the entries that are drawn now, or empty without icons. */
    private final List<Integer> entryHeights = new ArrayList<>();

    public TextList getLines() {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return new TextList();
        }
        return this.allLines(player, getSortedEffects(player)).build();
    }

    @Override
    public void render(
            final GuiGraphicsExtractor drawContext, final DeltaTracker renderTickCounter) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        final Font renderer = Minecraft.getInstance().font;
        final StatusEffectHudConfig config = this.getElementConfig();
        final List<MobEffectInstance> effects = getSortedEffects(player);
        if (!config.showIcons || effects.isEmpty()) {
            this.entryHeights.clear();
            this.renderLines(drawContext, renderer, this.allLines(player, effects));
            return;
        }

        final CoreSettings coreSettings = config.coreSettings;
        final int elementPadding = HudRendererLib.getPadding(coreSettings);
        final List<Entry> entries = entries(renderer, player, config, effects);
        this.entryHeights.clear();
        int textWidth = 0;
        for (Entry entry : entries) {
            this.entryHeights.add(entry.height(renderer));
            textWidth = Math.max(textWidth, entry.textWidth());
        }
        if (entries.size() > 1) {
            // the count of those that a low box leaves out
            textWidth = Math.max(textWidth, renderer.width(HudSpace.leftOut(entries.size() - 1)));
        }
        final ElementCorners box =
                HudRenderer.place(
                        coreSettings,
                        ICON_TEXT_OFFSET + textWidth + HudRenderer.textPadding(coreSettings),
                        this.boxHeight(entries.size(), 0));
        if (coreSettings.hasNoRoom) {
            return;
        }
        HudRenderer.renderBackdrop(drawContext, box, coreSettings);
        shorten(
                entries,
                this.entriesWithin(box.bottom - box.top),
                this.hasRoomForCount(box.bottom - box.top),
                renderer,
                box.right - box.left - HudRenderer.textPadding(coreSettings) - ICON_TEXT_OFFSET);

        final int posX = box.left + elementPadding * 2;
        final int posY = box.top + this.topPadding();
        final int elementWidth = box.right - box.left - HudRenderer.textPadding(coreSettings);
        final int textColour = HudRendererLib.getTextColour(coreSettings);
        int entryPosY = posY;
        for (Entry entry : entries) {
            if (entry.effect() != null) {
                drawContext.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        Hud.getMobEffectSprite(entry.effect().getEffect()),
                        posX,
                        entryPosY - ICON_RAISE,
                        ICON_SIZE,
                        ICON_SIZE);
            }
            // text shorter than the icon (the name alone) is centred on it; the +1 rounds towards
            // the glyphs'
            // shadow row, which puts as many empty rows above the text as below it
            final int textHeight = renderer.lineHeight * entry.rows().size();
            int rowPosY = entryPosY + (entry.height(renderer) - textHeight + 1) / 2;
            for (FormattedCharSequence row : entry.rows()) {
                HudRenderer.drawText(
                        drawContext,
                        renderer,
                        row,
                        HudRenderer.alignContentX(
                                coreSettings,
                                posX + ICON_TEXT_OFFSET,
                                elementWidth - ICON_TEXT_OFFSET,
                                renderer.width(row)),
                        rowPosY,
                        textColour,
                        coreSettings);
                rowPosY += renderer.lineHeight;
            }
            entryPosY += entry.height(renderer) + elementPadding;
        }
    }

    private void renderLines(
            final GuiGraphicsExtractor drawContext, final Font renderer, final NumberLines lines) {
        final CoreSettings settings = this.getElementConfig().coreSettings;
        if (lines.size() == 0) {
            HudRenderer.hide(settings);
            return;
        }
        final int padding = HudRenderer.textPadding(settings);
        final ElementCorners box =
                HudRenderer.place(
                        settings,
                        lines.width() + padding,
                        HudSpace.boxHeight(settings, lines.size()));
        if (settings.hasNoRoom) {
            return;
        }
        HudSpace.shorten(lines, HudSpace.linesWithin(settings, box.bottom - box.top));
        HudRenderer.drawLines(
                renderer, drawContext, lines.build(box.right - box.left - padding), box, settings);
    }

    /** Enough for the first icon, which is raised above its text. */
    private int topPadding() {
        return Math.max(
                HudRendererLib.getPadding(this.getElementConfig().coreSettings) * 2, ICON_RAISE);
    }

    /** The height of the box around the first {@code count} effects and what is below them. */
    private int boxHeight(final int count, final int rest) {
        final int padding = HudRendererLib.getPadding(this.getElementConfig().coreSettings);
        // an icon's art ends with the letters beside it
        int height = this.topPadding() + padding + rest - HudRenderer.EMPTY_ROWS;
        for (int i = 0; i < count; i++) {
            height += this.entryHeights.get(i) + padding;
        }
        return height;
    }

    /** The count of the effects that are left out, below the others. */
    private int countHeight() {
        return Minecraft.getInstance().font.lineHeight
                + HudRendererLib.getPadding(this.getElementConfig().coreSettings);
    }

    /** How many effects fit, with the count of the others below them if that fits too. */
    private int entriesWithin(final int maxHeight) {
        if (this.boxHeight(this.entryHeights.size(), 0) <= maxHeight) {
            return this.entryHeights.size();
        }
        int count = this.entryHeights.size() - 1;
        while (count > 1 && this.boxHeight(count, this.countHeight()) > maxHeight) {
            count--;
        }
        return count;
    }

    private boolean hasRoomForCount(final int height) {
        return this.boxHeight(this.entriesWithin(height), this.countHeight()) <= height;
    }

    @Override
    public int leastHeight(final int fullHeight) {
        return Math.min(
                fullHeight,
                this.entryHeights.isEmpty()
                        ? HudSpace.boxHeight(this.getElementConfig().coreSettings, LEAST_LINES)
                        : this.boxHeight(1, 0));
    }

    @Override
    public int heightWithin(final int fullHeight, final int maxHeight) {
        if (this.entryHeights.isEmpty()) {
            final CoreSettings settings = this.getElementConfig().coreSettings;
            return HudSpace.boxHeight(settings, HudSpace.linesWithin(settings, maxHeight));
        }
        return this.boxHeight(
                this.entriesWithin(maxHeight),
                this.hasRoomForCount(maxHeight) ? this.countHeight() : 0);
    }

    @Override
    public int leaveOutOrder() {
        return 1;
    }

    /** Keeps {@code count} entries, and says how many others there are. */
    private static void shorten(
            final List<Entry> entries,
            final int count,
            final boolean hasRoomForCount,
            final Font renderer,
            final int width) {
        final int leftOut = entries.size() - count;
        if (leftOut <= 0) {
            return;
        }
        entries.subList(count, entries.size()).clear();
        final FormattedCharSequence text = HudSpace.leftOut(leftOut).getVisualOrderText();
        if (hasRoomForCount) {
            entries.add(new Entry(null, List.of(text), renderer.width(text)));
        } else {
            // there is only room for the first effect, so its last line also holds the count, or
            // only the count where both are too wide
            final List<FormattedCharSequence> rows = entries.getFirst().rows();
            final FormattedCharSequence both =
                    FormattedCharSequence.composite(
                            rows.getLast(), FormattedCharSequence.forward(" ", Style.EMPTY), text);
            if (renderer.width(both) <= width) {
                rows.set(rows.size() - 1, both);
            } else if (rows.size() > 1) {
                rows.set(rows.size() - 1, text);
            }
        }
    }

    /** An effect, or the count of the ones left out, which has no effect and no icon. */
    private record Entry(
            @Nullable MobEffectInstance effect, List<FormattedCharSequence> rows, int textWidth) {
        int height(final Font renderer) {
            final int textHeight = renderer.lineHeight * this.rows.size();
            return this.effect == null ? textHeight : Math.max(ICON_SIZE, textHeight);
        }
    }

    private static List<Entry> entries(
            final Font renderer,
            final LocalPlayer player,
            final StatusEffectHudConfig config,
            final List<MobEffectInstance> effects) {
        final int configuredWidth = HudRendererLib.getMaxWidth(config.coreSettings);
        final int maxWidth =
                configuredWidth > 0 ? configuredWidth : HudSpace.sideWidth(config.coreSettings);
        final int wrapWidth = Math.max(1, maxWidth - ICON_TEXT_OFFSET);
        final float tickRate = player.level().tickRateManager().tickrate();
        final List<Entry> entries = new ArrayList<>(effects.size());
        for (MobEffectInstance effect : effects) {
            final List<FormattedCharSequence> rows = new ArrayList<>();
            rows.addAll(renderer.split(getEffectName(effect), wrapWidth));
            if (config.showDurations) {
                rows.addAll(
                        renderer.split(
                                Component.literal(formatDuration(effect, tickRate)), wrapWidth));
            }
            int textWidth = 0;
            for (FormattedCharSequence row : rows) {
                textWidth = Math.max(textWidth, renderer.width(row));
            }
            entries.add(new Entry(effect, rows, textWidth));
        }
        return entries;
    }

    private static List<MobEffectInstance> getSortedEffects(final LocalPlayer player) {
        return Ordering.natural().sortedCopy(player.getActiveEffects());
    }

    private NumberLines allLines(final LocalPlayer player, final List<MobEffectInstance> effects) {
        final StatusEffectHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);
        final float tickRate = player.level().tickRateManager().tickrate();
        for (MobEffectInstance effect : effects) {
            final MutableComponent name = getEffectName(effect);
            if (config.showDurations) {
                lines.line("effects")
                        .label(name.append(": "))
                        .value(formatDuration(effect, tickRate), WIDEST_DURATION);
            } else {
                lines.line("effects").text(name);
            }
        }
        return lines;
    }

    /** The name the inventory gives the effect: its level is shown from II to X. */
    private static MutableComponent getEffectName(final MobEffectInstance effect) {
        final MutableComponent name = effect.getEffect().value().getDisplayName().copy();
        final int amplifier = effect.getAmplifier();
        if (amplifier >= 1 && amplifier <= MAX_TRANSLATED_AMPLIFIER) {
            name.append(" ").append(Component.translatable("enchantment.level." + (amplifier + 1)));
        }
        return name;
    }

    private static String formatDuration(final MobEffectInstance effect, final float tickRate) {
        if (effect.isInfiniteDuration()) {
            return "Infinite";
        }
        final CaptureInputs capture = CaptureInputs.current;
        final int ticks =
                capture != null && effect.getEffect().equals(MobEffects.SPEED)
                        ? capture.effectTicks
                        : effect.getDuration();
        return formatDuration(Mth.floor(ticks / tickRate));
    }

    public static String formatDuration(final int totalSeconds) {
        final int hours = totalSeconds / SECONDS_PER_HOUR;
        final int minutes = totalSeconds / SECONDS_PER_MINUTE % SECONDS_PER_MINUTE;
        final int seconds = totalSeconds % SECONDS_PER_MINUTE;
        if (hours > 0) {
            return "%d:%02d:%02d".formatted(hours, minutes, seconds);
        }
        return "%d:%02d".formatted(minutes, seconds);
    }

    @Override
    public StatusEffectHudConfig getElementConfig() {
        return getConfig().statusEffectHudConfig;
    }
}
