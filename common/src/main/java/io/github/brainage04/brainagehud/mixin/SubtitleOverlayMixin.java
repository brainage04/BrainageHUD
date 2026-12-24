package io.github.brainage04.brainagehud.mixin;

import io.github.brainage04.brainagehud.hud.SubtitlesHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.client.sounds.SoundEventListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubtitleOverlay.class)
public abstract class SubtitleOverlayMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean isListening;

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void extractRenderState$hideVanillaSubtitles(
            final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
        if (!SubtitlesHud.isActive()) {
            return;
        }

        if (this.isListening) {
            this.minecraft.getSoundManager().removeListener((SoundEventListener) this);
            this.isListening = false;
        }
        ci.cancel();
    }
}
