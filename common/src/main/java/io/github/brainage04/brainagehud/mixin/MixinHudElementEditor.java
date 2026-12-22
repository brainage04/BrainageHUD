package io.github.brainage04.brainagehud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the editor's own text and buttons off the elements: the help is the tooltip of a Help
 * button, the details of an element are a tooltip beside it, and the buttons share the width of the
 * hotbar.
 */
@Mixin(HudElementEditor.class)
abstract class MixinHudElementEditor extends Screen {
    @Unique private static final int brainagehud$CLOSE_BUTTON_WIDTH = 69;
    @Unique private static final int brainagehud$HELP_BUTTON_WIDTH = 36;
    @Unique private static final int brainagehud$BUTTON_GAP = 4;

    /** The space a tooltip's frame takes around its text. */
    @Unique private static final int brainagehud$TOOLTIP_MARGIN = 6;

    @Shadow @Final public Button button1;
    @Shadow @Final public Button button2;
    @Shadow public int selectedElementIndex;
    @Shadow public int highlightedElementIndex;

    @Unique private Button brainagehud$helpButton;
    @Unique private boolean brainagehud$needsHelpText;

    private MixinHudElementEditor(final Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void init$placeButtonsOverHotbar(final CallbackInfo ci) {
        final int width =
                brainagehud$CLOSE_BUTTON_WIDTH * 2
                        + brainagehud$HELP_BUTTON_WIDTH
                        + brainagehud$BUTTON_GAP * 2;
        final int left = (this.width - width) / 2;
        final int y = this.button1.getY();
        this.button1.setWidth(brainagehud$CLOSE_BUTTON_WIDTH);
        this.button1.setX(left);
        this.button2.setWidth(brainagehud$CLOSE_BUTTON_WIDTH);
        this.button2.setX(this.button1.getRight() + brainagehud$BUTTON_GAP);
        this.brainagehud$helpButton =
                this.addRenderableWidget(
                        Button.builder(Component.literal("Help"), _ -> {})
                                .bounds(
                                        this.button2.getRight() + brainagehud$BUTTON_GAP,
                                        y,
                                        brainagehud$HELP_BUTTON_WIDTH,
                                        Button.DEFAULT_HEIGHT)
                                .build());
        this.brainagehud$needsHelpText = true;
    }

    @Redirect(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void extractRenderState$skipTextOverElements(
            final GuiGraphicsExtractor graphics,
            final Font font,
            final Component line,
            final int x,
            final int y,
            final int colour) {}

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void extractRenderState$showTextInTooltips(
            final GuiGraphicsExtractor graphics,
            final int mouseX,
            final int mouseY,
            final float delta,
            final CallbackInfo ci,
            @Local final TextList lines) {
        // the editor lists its help, an empty line, then the details of the element, if any
        final int separator = lines.indexOf(Component.empty());
        if (this.brainagehud$needsHelpText) {
            this.brainagehud$needsHelpText = false;
            this.brainagehud$helpButton.setTooltip(
                    Tooltip.create(
                            ComponentUtils.formatList(
                                    lines.subList(0, separator), CommonComponents.NEW_LINE)));
        }

        final int element =
                this.highlightedElementIndex != CoreSettingsIdAssigner.INVALID_ID
                        ? this.highlightedElementIndex
                        : this.selectedElementIndex;
        if (element == CoreSettingsIdAssigner.INVALID_ID) {
            return;
        }
        final ElementCorners corners = HudElementEditor.CORE_SETTINGS_ELEMENTS.get(element).corners;
        final List<Component> details = lines.subList(separator + 1, lines.size());
        graphics.setTooltipForNextFrame(
                this.font,
                details.stream().map(Component::getVisualOrderText).toList(),
                (screenWidth, screenHeight, _, _, width, height) -> {
                    final int right = corners.right + brainagehud$TOOLTIP_MARGIN;
                    return new Vector2i(
                            right + width + brainagehud$TOOLTIP_MARGIN <= screenWidth
                                    ? right
                                    : Math.max(
                                            brainagehud$TOOLTIP_MARGIN,
                                            corners.left - brainagehud$TOOLTIP_MARGIN - width),
                            Math.clamp(
                                    corners.top + brainagehud$TOOLTIP_MARGIN,
                                    brainagehud$TOOLTIP_MARGIN,
                                    Math.max(
                                            brainagehud$TOOLTIP_MARGIN,
                                            screenHeight - brainagehud$TOOLTIP_MARGIN - height)));
                },
                mouseX,
                mouseY,
                false);
    }
}
