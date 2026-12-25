package com.oliver.daedalon.mixin.client.frapi;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.daedalon.client.model.obj.ShaderTerrainNormalBridge;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockRenderer.class, remap = false)
abstract class TerrainRenderContextMixin {
    @WrapOperation(method = "bufferQuad", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/builder/ChunkMeshBufferBuilder;push("
                    + "[Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V"),
            remap = false, require = 1)
    private void daedalon$captureVertexNormals(ChunkMeshBufferBuilder buffer, ChunkVertexEncoder.Vertex[] vertices,
            int bits, Operation<Void> original, MutableQuadViewImpl quad, float[] brightness, Material material) {
        boolean containedWater = ShaderTerrainNormalBridge.isContainedWaterQuad(quad.tag());
        if ((!ShaderTerrainNormalBridge.isObjQuad(quad.tag()) && !containedWater)
                || !quad.hasAllVertexNormals()) {
            original.call(buffer, vertices, bits);
            return;
        }

        // Sodium 0.6 preserves FRAPI order for triangles (A-B-C-C) and quads.
        if (containedWater) {
            ShaderTerrainNormalBridge.publishContainedWater(
                    quad.tag(), vertices,
                    quad.normalX(0), quad.normalY(0), quad.normalZ(0),
                    quad.normalX(1), quad.normalY(1), quad.normalZ(1),
                    quad.normalX(2), quad.normalY(2), quad.normalZ(2),
                    quad.normalX(3), quad.normalY(3), quad.normalZ(3)
            );
        } else if (ShaderTerrainNormalBridge.isGlazingObjQuad(quad.tag())) {
            ShaderTerrainNormalBridge.publishGlazing(
                    vertices,
                    quad.normalX(0), quad.normalY(0), quad.normalZ(0),
                    quad.normalX(1), quad.normalY(1), quad.normalZ(1),
                    quad.normalX(2), quad.normalY(2), quad.normalZ(2),
                    quad.normalX(3), quad.normalY(3), quad.normalZ(3)
            );
        } else if (ShaderTerrainNormalBridge.isFlameObjQuad(quad.tag())) {
            ShaderTerrainNormalBridge.publishFlame(
                    vertices,
                    quad.normalX(0), quad.normalY(0), quad.normalZ(0),
                    quad.normalX(1), quad.normalY(1), quad.normalZ(1),
                    quad.normalX(2), quad.normalY(2), quad.normalZ(2),
                    quad.normalX(3), quad.normalY(3), quad.normalZ(3)
            );
        } else {
            ShaderTerrainNormalBridge.publish(
                    vertices,
                    quad.normalX(0), quad.normalY(0), quad.normalZ(0),
                    quad.normalX(1), quad.normalY(1), quad.normalZ(1),
                    quad.normalX(2), quad.normalY(2), quad.normalZ(2),
                    quad.normalX(3), quad.normalY(3), quad.normalZ(3)
            );
        }
        try {
            original.call(buffer, vertices, bits);
        } finally {
            ShaderTerrainNormalBridge.discard();
        }
    }
}
