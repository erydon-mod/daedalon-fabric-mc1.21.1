package com.oliver.daedalon.mixin.client.sodium;

import com.oliver.daedalon.client.model.obj.DecorLightView;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = LevelSlice.class, remap = false)
abstract class WorldSliceLightMixin implements DecorLightView {
    @Shadow @Final private static int SECTION_ARRAY_LENGTH;
    @Shadow @Final private ChunkNibbleArray[][] lightArrays;
    @Shadow private int originBlockX;
    @Shadow private int originBlockY;
    @Shadow private int originBlockZ;

    @Override
    public int daedalon$packedLight(BlockPos pos) {
        int x = pos.getX() - originBlockX;
        int y = pos.getY() - originBlockY;
        int z = pos.getZ() - originBlockZ;

        int sectionX = x >> 4;
        int sectionY = y >> 4;
        int sectionZ = z >> 4;
        if (sectionX < 0 || sectionX >= SECTION_ARRAY_LENGTH
                || sectionY < 0 || sectionY >= SECTION_ARRAY_LENGTH
                || sectionZ < 0 || sectionZ >= SECTION_ARRAY_LENGTH) {
            return -1;
        }

        // Sodium snapshots complete light sections, even where its block-state queries are clipped.
        ChunkNibbleArray[] section = lightArrays[LevelSlice.getLocalSectionIndex(sectionX, sectionY, sectionZ)];
        ChunkNibbleArray block = section[LightType.BLOCK.ordinal()];
        if (block == null) {
            return -1; // The render worker has not copied a snapshot into this slot.
        }
        ChunkNibbleArray sky = section[LightType.SKY.ordinal()];
        int blockLevel = block.get(x & 15, y & 15, z & 15);
        int skyLevel = sky == null ? 0 : sky.get(x & 15, y & 15, z & 15);
        return blockLevel | (skyLevel << 4);
    }
}
