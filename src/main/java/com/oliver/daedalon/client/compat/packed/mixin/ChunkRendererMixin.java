package com.oliver.daedalon.client.compat.packed.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.oliver.daedalon.client.compat.packed.TriangleDraws;
import com.oliver.daedalon.client.compat.packed.TriangleStorage;

import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlTessellation;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.SharedQuadIndexBuffer;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DefaultChunkRenderer.class, remap = false)
abstract class ChunkRendererMixin {
    @Shadow @Final private SharedQuadIndexBuffer sharedIndexBuffer;

    @Inject(method = "render", at = @At("HEAD"))
    private void daedalon$selectPass(
            ChunkRenderMatrices matrices,
            CommandList commands,
            ChunkRenderListIterable lists,
            TerrainRenderPass pass,
            CameraTransform camera,
            CallbackInfo ci) {
        TriangleDraws.begin(sharedIndexBuffer, pass);
    }

    @Inject(method = "fillCommandBuffer", at = @At("HEAD"))
    private static void daedalon$startRegion(
            MultiDrawBatch batch,
            RenderRegion region,
            SectionRenderDataStorage storage,
            ChunkRenderList list,
            CameraTransform camera,
            TerrainRenderPass pass,
            boolean cull,
            CallbackInfo ci) {
        TriangleDraws.regionStart(batch, region, (TriangleStorage) storage);
    }

    @Inject(method = "fillCommandBuffer", at = @At("RETURN"))
    private static void daedalon$sealSource(
            MultiDrawBatch batch,
            RenderRegion region,
            SectionRenderDataStorage storage,
            ChunkRenderList list,
            CameraTransform camera,
            TerrainRenderPass pass,
            boolean cull,
            CallbackInfo ci) {
        TriangleDraws.seal(batch);
    }

    @Inject(method = "prepareTessellation", at = @At("RETURN"))
    private void daedalon$bindRegion(
            CommandList cmd, RenderRegion region, CallbackInfoReturnable<GlTessellation> cir) {
        TriangleDraws.tessellation(region, cir.getReturnValue());
    }

    @Inject(method = "addNonIndexedDrawCommands", at = @At("HEAD"))
    private static void daedalon$record(
            MultiDrawBatch batch, long section, int mask, CallbackInfo ci) {
        TriangleDraws.record(batch, section, mask);
    }

    // Sodium has finished sizing the standard EBO against untouched element counts at this point.
    @WrapMethod(method = "executeDrawBatch")
    private static void daedalon$selectIndices(
            CommandList cmd, GlTessellation tess, MultiDrawBatch batch, Operation<Void> original) {
        var submission = TriangleDraws.compact(tess, batch);
        try {
            original.call(cmd, tess, submission);
            if (submission != batch) TriangleDraws.submitted(submission.size > batch.size);
        } finally {
            if (submission != batch) TriangleDraws.finished();
        }
    }

    @Inject(method = "delete", at = @At("HEAD"))
    private void daedalon$deleteBatch(CommandList commands, CallbackInfo ci) {
        TriangleDraws.delete();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void daedalon$finishPass(CallbackInfo ci) {
        TriangleDraws.clear();
    }
}
