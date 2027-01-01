package io.github.brainage04.brainagehud.mixin;

import io.github.brainage04.brainagehud.util.IFadedItem;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(GuiItemRenderState.class)
abstract class MixinGuiItemRenderState implements IFadedItem {
    @Unique private int brainagehud$alpha = IFadedItem.OPAQUE;

    @Override
    public void brainagehud$setAlpha(final int alpha) {
        this.brainagehud$alpha = alpha;
    }

    @Override
    public int brainagehud$alpha() {
        return this.brainagehud$alpha;
    }
}
