package com.oliver.daedalon.mixin.client.indium;

import com.oliver.daedalon.client.model.obj.DecorSurfaceLighting;
import link.infra.indium.renderer.mesh.MutableQuadViewImpl;
import link.infra.indium.renderer.render.AbstractBlockRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retain explicitly sampled block light across Indium's native lighting pass. */
@Mixin(value = AbstractBlockRenderContext.class, remap = false)
abstract class SampledBlockLightMixin {
    @Inject(method = "shadeQuad", at = @At("HEAD"))
    private void daedalon$saveBlockLight(MutableQuadViewImpl quad, boolean vanilla, boolean ao, boolean emissive,
                                        CallbackInfo ci) {
        DecorSurfaceLighting.saveBlockChannel(quad);
    }

    @Inject(method = "shadeQuad", at = @At("RETURN"))
    private void daedalon$restoreBlockLight(MutableQuadViewImpl quad, boolean vanilla, boolean ao, boolean emissive,
                                           CallbackInfo ci) {
        DecorSurfaceLighting.restoreBlockChannel(quad);
    }
}
