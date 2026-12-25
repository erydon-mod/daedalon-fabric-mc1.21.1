package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.irisshaders.iris.shadows.ShadowRenderer;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ShadowRenderer.class, remap = false)
abstract class ShadowPhasesMixin {
    @Inject(method = "renderShadows", at = @At("HEAD"))
    private void beginShadows(CallbackInfo callback) { DetailedGpuTimings.start("shadow"); }
    @Inject(method = "renderShadows", at = @At("RETURN"))
    private void endShadows(CallbackInfo callback) { DetailedGpuTimings.end(); }

    @Inject(method = "generateMipmaps", at = @At("HEAD"))
    private void beginMips(CallbackInfo callback) { DetailedGpuTimings.start("shadow/mipmaps"); }
    @Inject(method = "generateMipmaps", at = @At("RETURN"))
    private void endMips(CallbackInfo callback) { DetailedGpuTimings.end(); }

    @Inject(method = "copyPreTranslucentDepth", at = @At("HEAD"))
    private void beginDepthCopy(CallbackInfo callback) { DetailedGpuTimings.start("shadow/depthCopy"); }
    @Inject(method = "copyPreTranslucentDepth", at = @At("RETURN"))
    private void endDepthCopy(CallbackInfo callback) { DetailedGpuTimings.end(); }

    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void beginEntities(CallbackInfoReturnable<Integer> callback) { DetailedGpuTimings.start("shadow/entitySubmission"); }
    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void endEntities(CallbackInfoReturnable<Integer> callback) { DetailedGpuTimings.end(); }

    @Inject(method = "renderBlockEntities", at = @At("HEAD"))
    private void beginBlockEntities(CallbackInfoReturnable<Integer> callback) { DetailedGpuTimings.start("shadow/blockEntitySubmission"); }
    @Inject(method = "renderBlockEntities", at = @At("RETURN"))
    private void endBlockEntities(CallbackInfoReturnable<Integer> callback) { DetailedGpuTimings.end(); }

    @Inject(method = "renderShadows", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/class_4597$class_4598;method_22993()V"))
    private void beginFlush(CallbackInfo callback) { DetailedGpuTimings.start("shadow/entityFlush"); }
    @Inject(method = "renderShadows", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/class_4597$class_4598;method_22993()V", shift = At.Shift.AFTER))
    private void endFlush(CallbackInfo callback) { DetailedGpuTimings.end(); }
}
