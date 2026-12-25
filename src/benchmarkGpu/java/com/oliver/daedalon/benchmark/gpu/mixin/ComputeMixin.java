package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.irisshaders.iris.gl.program.ComputeProgram;

@Mixin(value = ComputeProgram.class, remap = false)
abstract class ComputeMixin {
    @Inject(method = "dispatch", at = @At("HEAD"))
    private void begin(CallbackInfo callback) {
        if (DetailedGpuTimings.sampling()) {
            var program = (ComputeProgram) (Object) this;
            DetailedGpuTimings.start("compute/" + DetailedGpuTimings.program(program.getProgramId()));
        }
    }
    @Inject(method = "dispatch", at = @At("RETURN"))
    private void end(CallbackInfo callback) { DetailedGpuTimings.end(); }
}
