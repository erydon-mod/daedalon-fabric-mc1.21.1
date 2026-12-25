package com.oliver.daedalon.client.compat.packed.mixin;

import com.oliver.daedalon.client.compat.packed.SectionTriangles;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.oliver.daedalon.client.model.obj.ObjMeshBakedModel", remap = false)
abstract class ObjModelMixin {
    @Inject(method = "emitBlockQuads", at = @At("HEAD"))
    private void daedalon$placedObj(CallbackInfo ci) {
        SectionTriangles.sawModel();
    }
}
