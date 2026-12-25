package com.oliver.daedalon.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

/** Only the dust payload needs the visible material. Collision and fall damage use the actual cell. */
public final class LandingParticleSurface {
    private LandingParticleSurface() {}

    public static BlockState resolve(BlockView world, BlockPos pos, BlockState hit) {
        // Use the helper's stored offset and a loaded-only lookup. A cosmetic
        // effect must never load chunks or search for a neighbouring assembly.
        Block block = hit.getBlock();
        BlockPos anchor;
        if (block instanceof CapitalPartBlock) anchor = CapitalPartBlock.anchorPos(pos, hit);
        else if (block instanceof FountainBasinPartBlock) anchor = FountainBasinPartBlock.anchorPos(pos, hit);
        else if (block instanceof MonopterosPartBlock) anchor = MonopterosPartBlock.anchorPos(pos, hit);
        else if (block instanceof ObeliskPartBlock) anchor = ObeliskPartBlock.anchorPos(pos, hit);
        else if (block instanceof LanternPartBlock) anchor = pos.up(-LanternPartBlock.cellYOffset(hit));
        else return hit;

        BlockState owner = LanternSupport.loadedState(world, anchor);
        return DecorAssemblyShapes.isOwnedHelper(hit, pos, anchor, owner) ? owner : hit;
    }
}
