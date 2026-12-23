package io.github.brainage04.brainagehud.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.brainagehud.hud.custom.ArmourInfoHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the editor move an element that yielded to another from where it is drawn. */
@Mixin(HudElementEditor.class)
abstract class MixinHudElementEditor {
    @Shadow public int selectedElementIndex;
    @Shadow public double selectedElementX;
    @Shadow public double selectedElementY;

    @Unique private boolean brainagehud$startsWhereDrawn;

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void mouseClicked$newSelection(
            final MouseButtonEvent event,
            final boolean doubleClick,
            final CallbackInfoReturnable<Boolean> cir) {
        this.brainagehud$startsWhereDrawn = false;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"))
    private void keyPressed$beforeMove(
            final KeyEvent event, final CallbackInfoReturnable<Boolean> cir) {
        if (event.key() == InputConstants.KEY_SPACE
                && this.selectedElementIndex != CoreSettingsIdAssigner.INVALID_ID) {
            this.brainagehud$startWhereDrawn();
        }
        if (event.key() == InputConstants.KEY_DOWN) {
            // presses up may have moved the setting behind an element that holds this one down
            this.brainagehud$startsWhereDrawn = false;
        }
    }

    @Inject(method = "updateElementPosition", at = @At("HEAD"))
    private void updateElementPosition$beforeMove(
            final int deltaX, final int deltaY, final CallbackInfo ci) {
        this.brainagehud$startWhereDrawn();
    }

    @Unique
    private void brainagehud$startWhereDrawn() {
        if (!this.brainagehud$startsWhereDrawn) {
            this.brainagehud$startsWhereDrawn = true;
            final CoreSettingsElement element =
                    HudElementEditor.CORE_SETTINGS_ELEMENTS.get(this.selectedElementIndex);
            final int shift = HudSpace.drawnShift(element);
            element.coreSettings.y += shift;
            this.selectedElementY += shift;
            if (element.coreSettings == ConfigUtils.getConfig().armourInfoHudConfig.coreSettings) {
                final int shiftX = ArmourInfoHud.takeFromHotbar();
                element.coreSettings.x += shiftX;
                this.selectedElementX += shiftX;
            }
        }
    }
}
