package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.irisshaders.iris.pipeline.FinalPassRenderer;

@Mixin(value = FinalPassRenderer.class, remap = false)
abstract class FinalPassMixin {
    @Inject(method = "renderFinalPass", at = @At("HEAD"))
    private void beginFinal(CallbackInfo callback) { DetailedGpuTimings.start("finalPassIncludingCopies"); }
    @Inject(method = "renderFinalPass", at = @At("RETURN"))
    private void endFinal(CallbackInfo callback) { DetailedGpuTimings.end(); }
}
