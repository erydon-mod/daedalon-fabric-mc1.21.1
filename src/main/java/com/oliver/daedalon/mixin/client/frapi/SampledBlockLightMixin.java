package com.oliver.daedalon.mixin.client.frapi;

import com.oliver.daedalon.client.model.obj.DecorSurfaceLighting;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.frapi.render.AbstractBlockRenderContext;
import net.caffeinemc.mods.sodium.client.model.light.LightMode;
import net.fabricmc.fabric.api.renderer.v1.material.ShadeMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retain explicitly sampled block light across Sodium's native FRAPI lighting pass. */
@Mixin(value = AbstractBlockRenderContext.class, remap = false)
abstract class SampledBlockLightMixin {
    @Inject(method = "shadeQuad", at = @At("HEAD"))
    private void daedalon$saveBlockLight(MutableQuadViewImpl quad, LightMode lighting, boolean emissive, ShadeMode shade,
                                        CallbackInfo ci) {
        DecorSurfaceLighting.saveBlockChannel(quad);
    }

    @Inject(method = "shadeQuad", at = @At("RETURN"))
    private void daedalon$restoreBlockLight(MutableQuadViewImpl quad, LightMode lighting, boolean emissive, ShadeMode shade,
                                           CallbackInfo ci) {
        DecorSurfaceLighting.restoreBlockChannel(quad);
    }
}
