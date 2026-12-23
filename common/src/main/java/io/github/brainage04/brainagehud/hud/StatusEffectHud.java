package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import com.google.common.collect.Ordering;
import io.github.brainage04.brainagehud.config.hud.basic.StatusEffectHudConfig;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import org.jetbrains.annotations.Nullable;

public class StatusEffectHud implements IYieldingHudElement<StatusEffectHudConfig> {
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

    // the text wraps and ends differently once the element has moved below its neighbours
    private final OncePerTick<TextList> measuredLines = new OncePerTick<>(this::buildLines);
    private final OncePerTick<List<Entry>> measuredEntries = new OncePerTick<>(this::buildEntries);
    private final OncePerTick<TextList> drawnLines = new OncePerTick<>(this::buildLines);
    private final OncePerTick<List<Entry>> drawnEntries = new OncePerTick<>(this::buildEntries);
    private int measuredY;
    private int drawnY;

    public TextList getLines() {
        return this.measuredLines.get();
    }

    private TextList buildLines() {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return new TextList();
        }
        return this.getLines(player, getSortedEffects(player));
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
        if (config.coreSettings.y != this.drawnY) {
            this.drawnY = config.coreSettings.y;
            this.drawnLines.expire();
            this.drawnEntries.expire();
        }
        final boolean hasMoved = this.drawnY != this.measuredY;
        final List<Entry> allEntries =
                config.showIcons
                        ? (hasMoved ? this.drawnEntries : this.measuredEntries).get()
                        : List.of();
        if (allEntries.isEmpty()) {
            HudRenderer.renderElement(
                    renderer,
                    drawContext,
                    (hasMoved ? this.drawnLines : this.measuredLines).get(),
                    config.coreSettings);
            return;
        }

        final CoreSettings coreSettings = config.coreSettings;
        final int elementPadding = HudRendererLib.getPadding(coreSettings);
        List<Entry> entries = allEntries;
        int textWidth = 0;
        int elementHeight = elementPadding;
        for (Entry entry : entries) {
            textWidth = Math.max(textWidth, entry.textWidth());
            elementHeight += entry.height(renderer) + elementPadding;
        }

        int elementWidth = ICON_TEXT_OFFSET + textWidth;
        final int room = HudSpace.heightAboveNext(coreSettings, elementWidth);
        if (elementHeight > room && entries.size() > 1) {
            entries = new ArrayList<>(allEntries);
            final int countHeight = renderer.lineHeight + elementPadding;
            while (entries.size() > 1 && elementHeight + countHeight > room) {
                elementHeight -= entries.removeLast().height(renderer) + elementPadding;
            }
            final Component leftOut = HudSpace.leftOut(allEntries.size() - entries.size());
            if (elementHeight + countHeight <= room) {
                final FormattedCharSequence row = leftOut.getVisualOrderText();
                entries.add(new Entry(null, List.of(row), renderer.width(row)));
                elementHeight += countHeight;
            } else {
                // there is only room for the first effect, so its name line also holds the count
                final Entry first = entries.removeFirst();
                final FormattedCharSequence name =
                        FormattedCharSequence.composite(
                                first.rows().getFirst(),
                                Component.literal(" ").append(leftOut).getVisualOrderText());
                final List<FormattedCharSequence> rows = new ArrayList<>(first.rows());
                rows.set(0, name);
                final int width = Math.max(first.textWidth(), renderer.width(name));
                entries.add(new Entry(first.effect(), rows, width));
                elementWidth = Math.max(elementWidth, ICON_TEXT_OFFSET + width);
            }
        }
        final int posX = HudRenderer.getPosX(coreSettings, elementWidth);
        final int posY = HudRenderer.getPosY(coreSettings, elementHeight);

        final ElementCorners paddedCorners =
                HudRenderer.getCornersWithPadding(
                        posX, posY, posX + elementWidth, posY + elementHeight, coreSettings);
        // with too little padding the raised first icon would stick out above the backdrop, so the
        // top then covers it
        paddedCorners.top = Math.min(paddedCorners.top, posY - ICON_RAISE);
        final ElementCorners corners = HudRenderer.setElementBounds(coreSettings, paddedCorners);
        HudRenderer.renderBackdrop(drawContext, corners, coreSettings);

        final int textColour = HudRendererLib.getTextColour(coreSettings);
        final boolean textShadows = HudRendererLib.getTextShadows(coreSettings);
        int entryPosY = posY;
        for (Entry entry : entries) {
            // effects that hide their icon keep its column, so their text lines up with the rest
            if (entry.effect() != null && entry.effect().showIcon()) {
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
                drawContext.text(
                        renderer,
                        row,
                        HudRenderer.alignContentX(
                                coreSettings,
                                posX + ICON_TEXT_OFFSET,
                                elementWidth - ICON_TEXT_OFFSET,
                                renderer.width(row)),
                        rowPosY,
                        textColour,
                        textShadows);
                rowPosY += renderer.lineHeight;
            }
            entryPosY += entry.height(renderer) + elementPadding;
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

    private List<Entry> buildEntries() {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return List.of();
        }
        final Font renderer = Minecraft.getInstance().font;
        final StatusEffectHudConfig config = this.getElementConfig();
        final List<MobEffectInstance> effects = getSortedEffects(player);
        final int configuredWidth = HudRendererLib.getMaxWidth(config.coreSettings);
        // the Fishing HUD comes and goes, so long names wrap beside it instead of making way
        final int besideFishing =
                HudSpace.widthBeside(
                        config.coreSettings,
                        getConfig().fishingHudConfig.coreSettings,
                        ICON_TEXT_OFFSET + HudSpace.MIN_TEXT_WIDTH);
        final int maxWidth =
                configuredWidth > 0 && besideFishing > 0
                        ? Math.min(configuredWidth, besideFishing)
                        : Math.max(configuredWidth, besideFishing);
        final int wrapWidth = Math.max(1, maxWidth - ICON_TEXT_OFFSET);
        final float tickRate = player.level().tickRateManager().tickrate();
        final List<Entry> entries = new ArrayList<>(effects.size());
        for (MobEffectInstance effect : effects) {
            final List<FormattedCharSequence> rows = new ArrayList<>();
            addRows(renderer, rows, getEffectName(effect), maxWidth, wrapWidth);
            if (config.showDurations) {
                addRows(
                        renderer,
                        rows,
                        Component.literal(formatDuration(effect, tickRate)),
                        maxWidth,
                        wrapWidth);
            }
            int textWidth = 0;
            for (FormattedCharSequence row : rows) {
                textWidth = Math.max(textWidth, renderer.width(row));
            }
            entries.add(new Entry(effect, rows, textWidth));
        }
        return entries;
    }

    private static void addRows(
            final Font renderer,
            final List<FormattedCharSequence> rows,
            final Component text,
            final int maxWidth,
            final int wrapWidth) {
        if (maxWidth > 0) {
            rows.addAll(renderer.split(text, wrapWidth));
        } else {
            rows.add(text.getVisualOrderText());
        }
    }

    private static List<MobEffectInstance> getSortedEffects(final LocalPlayer player) {
        return Ordering.natural().sortedCopy(player.getActiveEffects());
    }

    private TextList getLines(final LocalPlayer player, final List<MobEffectInstance> effects) {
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
        return HudSpace.linesAboveNext(config.coreSettings, lines);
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
        return formatDuration(Mth.floor(effect.getDuration() / tickRate));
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
    public Size size() {
        final StatusEffectHudConfig config = this.getElementConfig();
        this.measuredY = config.coreSettings.y;
        final List<Entry> shown = config.showIcons ? this.measuredEntries.get() : List.of();
        if (shown.isEmpty()) {
            return HudSpace.textSize(config.coreSettings, this.getLines(), 2);
        }
        final Font renderer = Minecraft.getInstance().font;
        int textWidth = 0;
        for (Entry entry : shown) {
            textWidth = Math.max(textWidth, entry.textWidth());
        }
        final int padding = HudRendererLib.getPadding(config.coreSettings);
        return new Size(
                ICON_TEXT_OFFSET + textWidth, shown.getFirst().height(renderer) + padding * 2);
    }

    @Override
    public StatusEffectHudConfig getElementConfig() {
        return getConfig().statusEffectHudConfig;
    }
}
