package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.google.common.collect.ImmutableSet;
import net.irisshaders.iris.gl.program.ProgramBuilder;

@Mixin(value = ProgramBuilder.class, remap = false)
abstract class ProgramNamesMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void recordProgramName(String name, int program, ImmutableSet<Integer> reservedTextureUnits, CallbackInfo callback) {
        DetailedGpuTimings.registerProgram(program, name);
    }
}
