package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ToggleSprintHudConfig;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Style;

public class ToggleSprintHud implements IBasicCoreHudElement<ToggleSprintHudConfig> {
    private static final String WIDEST_STATE = Boolean.toString(false);

    private final OncePerTick<TextList> lines = new OncePerTick<>(this::buildLines);

    @Override
    public TextList getLines() {
        return this.lines.get();
    }

    private TextList buildLines() {
        final NumberLines lines = new NumberLines(this.getElementConfig().coreSettings);

        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (player == null) {
            return lines.build();
        }

        if (this.getElementConfig().showInternalValues) {
            final Options options = minecraft.options;
            addInternalValues(lines, "Sprint", options.toggleSprint().get(), options.keySprint);
            addInternalValues(lines, "Sneak", options.toggleCrouch().get(), options.keyShift);
        }

        if (player.isSprinting()) {
            if (Minecraft.getInstance().options.toggleSprint().get()
                    && Minecraft.getInstance().options.keySprint.isDown()) {
                lines.line("state").text("[Sprinting (Toggled)]");
            } else {
                lines.line("state").text("[Sprinting (Vanilla)]");
            }
        }

        if (player.isShiftKeyDown()) {
            if (Minecraft.getInstance().options.toggleCrouch().get()
                    && Minecraft.getInstance().options.keyShift.isDown()) {
                lines.line("state").text("[Sneaking (Toggled)]");
            } else {
                lines.line("state").text("[Sneaking (Vanilla)]");
            }
        }

        if (lines.size() == 0) {
            lines.line("state")
                    .style(Style.EMPTY.applyFormat(ChatFormatting.GRAY))
                    .text("[Walking (Vanilla)]");
        }

        return lines.build();
    }

    private static void addInternalValues(
            final NumberLines lines,
            final String action,
            final boolean toggle,
            final KeyMapping key) {
        addInternalValue(lines, action + " toggle: ", toggle);
        addInternalValue(lines, action + " key: ", key.isDown());
    }

    private static void addInternalValue(
            final NumberLines lines, final String label, final boolean value) {
        lines.line("internalValues")
                .style(Style.EMPTY.applyFormat(ChatFormatting.GRAY))
                .label(label)
                .value(Boolean.toString(value), WIDEST_STATE);
    }

    @Override
    public boolean listsNamesAndValues() {
        return true;
    }

    @Override
    public ToggleSprintHudConfig getElementConfig() {
        return getConfig().toggleSprintHudConfig;
    }
}
