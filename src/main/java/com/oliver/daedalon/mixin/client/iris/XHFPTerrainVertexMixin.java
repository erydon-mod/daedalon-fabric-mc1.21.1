package com.oliver.daedalon.mixin.client.iris;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.oliver.daedalon.client.model.obj.ShaderSurfaceProfile;
import com.oliver.daedalon.client.model.obj.LanternFlame;
import com.oliver.daedalon.client.model.obj.LanternGlazing;
import com.oliver.daedalon.client.model.obj.ShaderTerrainNormalBridge;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.vertices.NormI8;
import net.irisshaders.iris.vertices.NormalHelper;
import net.irisshaders.iris.vertices.sodium.terrain.XHFPTerrainVertex;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.Fluids;
import org.joml.Vector2f;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = XHFPTerrainVertex.class, remap = false)
abstract class XHFPTerrainVertexMixin {
    @Shadow @Final private int stride;
    @Shadow @Final private int blockIdOffset;
    @Shadow @Final private int normalOffset;
    @Unique private final Vector2f daedalon$normal = new Vector2f();

    @ModifyReturnValue(method = "write(JI[Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)J",
            at = @At("RETURN"), remap = false, require = 1)
    private long daedalon$writeObjVertices(long result, long cursor, int material,
                                           ChunkVertexEncoder.Vertex[] vertices, int sectionIndex) {
        if (!ShaderTerrainNormalBridge.claim(vertices)) return result;
        try {
            // The Iris writer advances the pointer parameter itself. Use the returned end
            // position for both the compact attribute subsets and the full 36-byte layout.
            if (vertices.length != 4 || stride < 24 || stride > 36 || (stride & 3) != 0
                    || result <= 4L * stride) return result;
            long first = result - 4L * stride;
            if (cursor != first && cursor != result) return result;
            if (blockIdOffset == 20 && (ShaderTerrainNormalBridge.isClaimedContainedWater()
                    || ShaderTerrainNormalBridge.isClaimedGlazing() || ShaderTerrainNormalBridge.isClaimedFlame())) {
                int entity = daedalon$resolveEntity(MemoryUtil.memGetInt(first + blockIdOffset));
                for (int i = 0; i < 4; i++) MemoryUtil.memPutInt(first + i * (long) stride + blockIdOffset, entity);
            }
            if (normalOffset == (blockIdOffset == 0 ? 20 : 24) && normalOffset + 4 <= stride) {
                for (int i = 0; i < 4; i++) {
                    int normal = ShaderTerrainNormalBridge.nextNormal(0);
                    NormalHelper.octahedronEncode(daedalon$normal,
                            NormI8.unpackX(normal), NormI8.unpackY(normal), NormI8.unpackZ(normal));
                    int encoded = NormI8.pack(daedalon$normal.x, daedalon$normal.y, 0, 0);
                    long address = first + i * (long) stride + normalOffset;
                    // The upper two bytes store Iris's tangent, including its handedness.
                    MemoryUtil.memPutInt(address, (MemoryUtil.memGetInt(address) & 0xffff0000) | encoded);
                }
            }
            return result;
        } finally {
            ShaderTerrainNormalBridge.release();
        }
    }

    @Unique
    private static int daedalon$resolveEntity(int original) {
        var ids = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        int blockId = (original >>> 1) - 1;
        if (ShaderTerrainNormalBridge.isClaimedContainedWater()) {
            int water = ids == null ? -1 : ids.getOrDefault(Fluids.WATER.getDefaultState().getBlockState(), -1);
            if (ids != null && ShaderTerrainNormalBridge.isClaimedStationaryWater()) {
                water = ShaderSurfaceProfile.of(WorldRenderingSettings.INSTANCE).waterId(water,
                        ids.getOrDefault(Blocks.WATER_CAULDRON.getDefaultState(), -1));
            }
            return ((water + 1) << 1) | 1;
        }
        // Only the explicitly tagged panes and flames borrow glass or fire identities.
        int resolved = ShaderTerrainNormalBridge.isClaimedGlazing()
                ? LanternGlazing.shaderBlockId(ids, blockId) : LanternFlame.shaderBlockId(ids, blockId);
        return ((resolved + 1) << 1) | (original & 1);
    }
}
