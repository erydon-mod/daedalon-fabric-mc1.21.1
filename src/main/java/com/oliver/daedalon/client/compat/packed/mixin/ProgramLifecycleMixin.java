package com.oliver.daedalon.client.compat.packed.mixin;

import com.oliver.daedalon.client.compat.packed.TerrainProgram;

import net.caffeinemc.mods.sodium.client.gl.shader.GlProgram;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GlProgram.class, remap = false)
abstract class ProgramLifecycleMixin {
    @Inject(method = "delete", at = @At("HEAD"))
    private void daedalon$invalidate(CallbackInfo ci) {
        TerrainProgram.invalidate();
    }
}
