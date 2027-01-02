package io.github.brainage04.brainagehud.mixin;

import io.github.brainage04.brainagehud.hud.PerformanceHud;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DebugScreenEntryList.class)
public class MixinDebugScreenEntryList {
    @Inject(method = "isCurrentlyEnabled", at = @At("RETURN"), cancellable = true)
    private void isCurrentlyEnabled$enableGpuProfilerForPerformanceHud(
            final ResourceKey<DebugScreenEntry> entry, final CallbackInfoReturnable<Boolean> cir) {
        if (entry.equals(DebugScreenEntries.GPU_UTILIZATION)
                && PerformanceHud.isGpuProfilingEnabled()) {
            cir.setReturnValue(true);
        }
    }
}
