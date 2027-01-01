package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ToggleSprintHudConfig;
import io.github.brainage04.brainagehud.shared.EnumMovementState;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec2;

public class ToggleSprintHud implements IBasicCoreHudElement<ToggleSprintHudConfig> {
    private static final String WIDEST_STATE = Boolean.toString(false);

    @Override
    public TextList getLines() {
        final NumberLines lines = new NumberLines(this.getElementConfig().coreSettings);

        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (player == null) {
            return lines.build();
        }

        final Options options = minecraft.options;
        if (this.getElementConfig().showInternalValues) {
            addInternalValues(lines, "Sprint", options.toggleSprint().get(), options.keySprint);
            addInternalValues(lines, "Sneak", options.toggleCrouch().get(), options.keyShift);
        }

        final EnumMovementState state =
                EnumMovementState.of(
                        !player.input.getMoveVector().equals(Vec2.ZERO),
                        player.isSprinting(),
                        player.isShiftKeyDown(),
                        options.toggleSprint().get() && options.keySprint.isDown(),
                        options.toggleCrouch().get() && options.keyShift.isDown());
        if (state.muted()) {
            lines.line("state")
                    .style(Style.EMPTY.applyFormat(ChatFormatting.GRAY))
                    .text(state.label());
        } else {
            lines.line("state").text(state.label());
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
