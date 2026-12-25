package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.irisshaders.iris.shadows.ShadowCompositeRenderer;

@Mixin(value = ShadowCompositeRenderer.class, remap = false)
abstract class ShadowCompositeMixin {
    @Inject(method = "renderAll", at = @At("HEAD"))
    private void beginShadowComposite(CallbackInfo callback) { DetailedGpuTimings.start("shadow/composite"); }
    @Inject(method = "renderAll", at = @At("RETURN"))
    private void endShadowComposite(CallbackInfo callback) { DetailedGpuTimings.end(); }
}
