package io.github.brainage04.brainagehud.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.brainagehud.util.FadedItems;
import io.github.brainage04.brainagehud.util.IFadedItem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiGraphicsExtractor.class)
abstract class MixinGuiGraphicsExtractor {
    @ModifyExpressionValue(
            method =
                    "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
            at =
                    @At(
                            value = "NEW",
                            target =
                                    "net/minecraft/client/renderer/state/gui/GuiItemRenderState"))
    private GuiItemRenderState item$fade(final GuiItemRenderState item) {
        ((IFadedItem) (Object) item).brainagehud$setAlpha(FadedItems.alpha());
        return item;
    }
}
