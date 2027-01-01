package com.oliver.daedalon.client.compat.packed.mixin;

import com.oliver.daedalon.client.compat.packed.SectionTriangles;
import com.oliver.daedalon.client.compat.packed.TriangleDraws;
import com.oliver.daedalon.client.compat.packed.TriangleRuns;
import com.oliver.daedalon.client.compat.packed.TriangleStorage;

import net.caffeinemc.mods.sodium.client.gl.arena.GlBufferSegment;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SectionRenderDataStorage.class, remap = false)
abstract class SectionStorageMixin implements TriangleStorage {
    @Unique private TriangleRuns[][] daedalon$sections;
    @Unique private int daedalon$occupied;

    @Override
    public boolean daedalon$hasTriangles() {
        return daedalon$occupied != 0;
    }

    @Unique
    private void daedalon$set(int slot, TriangleRuns[] value) {
        if (daedalon$sections == null) {
            if (value == null) return;
            daedalon$sections = new TriangleRuns[256][];
        }
        if (daedalon$sections[slot] != null) daedalon$occupied--;
        daedalon$sections[slot] = value;
        if (value != null) daedalon$occupied++;
        if (daedalon$occupied == 0) daedalon$sections = null;
    }

    @Inject(method = "setVertexData", at = @At("RETURN"))
    private void daedalon$upload(
            int slot, GlBufferSegment segment, int[] counts, CallbackInfo ci) {
        daedalon$set(slot, SectionTriangles.uploaded(counts));
    }

    @Inject(method = "removeVertexData", at = @At("HEAD"))
    private void daedalon$invalidate(int slot, CallbackInfo ci) {
        daedalon$set(slot, null);
    }

    @Inject(method = "getDataPointer", at = @At("HEAD"))
    private void daedalon$select(int slot, CallbackInfoReturnable<Long> cir) {
        if (TriangleDraws.selecting(this)) TriangleDraws.select(daedalon$sections[slot]);
    }
}
