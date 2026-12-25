package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.irisshaders.iris.shadows.ShadowRenderingState;

@Mixin(value = RenderSectionManager.class, remap = false)
abstract class TerrainPassMixin {
    @Inject(method = "renderLayer", at = @At("HEAD"))
    private void begin(ChunkRenderMatrices matrices, TerrainRenderPass pass, double x, double y, double z, CallbackInfo callback) {
        if (!DetailedGpuTimings.sampling()) return;
        String name = pass == DefaultTerrainRenderPasses.SOLID ? "solid" : pass == DefaultTerrainRenderPasses.CUTOUT ? "cutout"
                : pass == DefaultTerrainRenderPasses.TRANSLUCENT ? "translucent" : "unknown";
        DetailedGpuTimings.start((ShadowRenderingState.areShadowsCurrentlyBeingRendered() ? "shadow/terrain/" : "terrain/") + name);
    }
    @Inject(method = "renderLayer", at = @At("RETURN"))
    private void end(CallbackInfo callback) { DetailedGpuTimings.end(); }
}
