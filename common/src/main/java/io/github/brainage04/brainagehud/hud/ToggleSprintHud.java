package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ToggleSprintHudConfig;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

public class ToggleSprintHud implements IBasicCoreHudElement<ToggleSprintHudConfig> {
    private static final String WIDEST_STATE = Boolean.toString(false);

    @Override
    public TextList getLines() {
        final TextList lines = new TextList();

        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (player == null) {
            return lines;
        }

        if (this.getElementConfig().showInternalValues) {
            final Options options = minecraft.options;
            final NumberLines values = new NumberLines(this.getElementConfig().coreSettings);
            addInternalValues(values, "Sprint: ", options.toggleSprint().get(), options.keySprint);
            addInternalValues(values, "Sneak: ", options.toggleCrouch().get(), options.keyShift);
            lines.addAll(values.build());
        }

        if (player.isSprinting()) {
            if (Minecraft.getInstance().options.toggleSprint().get()
                    && Minecraft.getInstance().options.keySprint.isDown()) {
                lines.add("[Sprinting (Toggled)]");
            } else {
                lines.add("[Sprinting (Vanilla)]");
            }
        }

        if (player.isShiftKeyDown()) {
            if (Minecraft.getInstance().options.toggleCrouch().get()
                    && Minecraft.getInstance().options.keyShift.isDown()) {
                lines.add("[Sneaking (Toggled)]");
            } else {
                lines.add("[Sneaking (Vanilla)]");
            }
        }

        if (lines.isEmpty()) {
            lines.add(Component.literal("[Walking (Vanilla)]").withStyle(ChatFormatting.GRAY));
        }

        return lines;
    }

    private static void addInternalValues(
            final NumberLines lines,
            final String label,
            final boolean toggle,
            final KeyMapping key) {
        lines.line("internal values")
                .style(Style.EMPTY.applyFormat(ChatFormatting.GRAY))
                .text(label)
                .value("toggle")
                .text(" ")
                .value(Boolean.toString(toggle), WIDEST_STATE)
                .text(", key down ")
                .value(Boolean.toString(key.isDown()), WIDEST_STATE);
    }

    @Override
    public ToggleSprintHudConfig getElementConfig() {
        return getConfig().toggleSprintHudConfig;
    }
}
