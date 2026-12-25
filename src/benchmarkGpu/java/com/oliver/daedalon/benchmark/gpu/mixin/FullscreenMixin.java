package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.irisshaders.iris.pathways.FullScreenQuadRenderer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

@Mixin(value = FullScreenQuadRenderer.class, remap = false)
abstract class FullscreenMixin {
    @Inject(method = "renderQuad", at = @At("HEAD"))
    private void begin(CallbackInfo callback) {
        if (DetailedGpuTimings.sampling()) {
            int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            DetailedGpuTimings.start("quad/" + DetailedGpuTimings.program(program));
        }
    }
    @Inject(method = "renderQuad", at = @At("RETURN"))
    private void end(CallbackInfo callback) { DetailedGpuTimings.end(); }
}
