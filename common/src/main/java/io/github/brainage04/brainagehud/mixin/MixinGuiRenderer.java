package io.github.brainage04.brainagehud.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.brainage04.brainagehud.util.IFadedItem;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiRenderer.class)
abstract class MixinGuiRenderer {
    /** The game draws every item with full colour. Its pipeline takes premultiplied alpha. */
    @ModifyExpressionValue(
            method = "submitBlitFromItemAtlas",
            at = @At(value = "CONSTANT", args = "intValue=-1"))
    private int submitBlitFromItemAtlas$fade(
            final int colour, @Local(argsOnly = true) final GuiItemRenderState item) {
        final int alpha = ((IFadedItem) (Object) item).brainagehud$alpha();
        return alpha == IFadedItem.OPAQUE ? colour : ARGB.color(alpha, alpha, alpha, alpha);
    }
}
