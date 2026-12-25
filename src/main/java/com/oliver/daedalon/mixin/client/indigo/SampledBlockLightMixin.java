package com.oliver.daedalon.mixin.client.indigo;

import com.oliver.daedalon.client.model.obj.DecorSurfaceLighting;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.MutableQuadViewImpl;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractBlockRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retain explicitly sampled block light across Indigo's native lighting pass. */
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
