package io.github.brainage04.brainagehud.hud;

import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A list of names and counts in the {@link HudStack}. */
interface IStackedHudElement<T extends ICoreSettingsContainer> extends IBasicCoreHudElement<T> {
    HudStack.EnumMember member();

    /** Every line of the list. */
    NumberLines allLines();

    @Override
    default boolean listsNamesAndValues() {
        return true;
    }

    @Override
    default int leaveOutOrder() {
        return this.member().leaveOutOrder();
    }

    @Override
    default TextList getLines() {
        return HudStack.shown(this.member());
    }

    default TextList buildLines() {
        final NumberLines lines = HudStack.takeLines(this);
        if (lines.size() == 0) {
            return new TextList();
        }
        if (!this.member().isStacked()) {
            return HudSpace.linesAboveNext(this.getElementConfig().getCoreSettings(), lines);
        }
        final int shown = HudStack.shownLines(this.member());
        if (shown == 0) {
            return new TextList();
        }
        HudSpace.shorten(lines, shown);
        return lines.build(HudStack.width());
    }

    @Override
    default void extractRenderState(
            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
        final CoreSettings settings = this.getElementConfig().getCoreSettings();
        if (!settings.enabled || !this.member().isStacked()) {
            HudRenderer.render(graphics, deltaTracker, this);
            return;
        }
        final TextList lines = this.getLines();
        final int shift = HudStack.shift(this.member());
        settings.y += shift;
        try {
            HudRenderer.renderElement(Minecraft.getInstance().font, graphics, lines, settings);
        } finally {
            settings.y -= shift;
        }
    }
}
