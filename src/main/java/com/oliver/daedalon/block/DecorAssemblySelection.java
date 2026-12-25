package com.oliver.daedalon.block;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.ArrayList;
import java.util.List;

/** A bounded snapshot of one decor object's actual cells, taken only on selection. */
public final class DecorAssemblySelection {
    private DecorAssemblySelection() {}

    public static List<BlockPos> cells(BlockView world, BlockPos hit) {
        BlockState state = world.getBlockState(hit);
        BlockPos anchor = hit;
        if (state.getBlock() instanceof MonopterosPartBlock) {
            anchor = MonopterosPartBlock.resolveAnchorPos(world, hit, state);
        } else if (state.getBlock() instanceof FountainBasinPartBlock) {
            anchor = FountainBasinPartBlock.resolveAnchorPos(world, hit, state);
        } else if (state.getBlock() instanceof ObeliskPartBlock) {
            anchor = ObeliskPartBlock.resolveAnchorPos(world, hit, state);
        }
        if (anchor == null) return List.of();
        BlockState owner = world.getBlockState(anchor);
        if (LouterionBasinBlock.isLarge(owner)) {
            List<BlockPos> cells = new ArrayList<>();
            cells.add(anchor.toImmutable());
            for (BlockPos offset : LouterionBasinBlock.geometry(owner).largeOffsets) {
                BlockPos pos = anchor.add(offset);
                var part=world.getBlockState(pos);
                if (isVisibleHelper(world,anchor,owner,pos,part)) cells.add(pos);
            }
            return List.copyOf(cells);
        }
        boolean dome = owner.getBlock() instanceof MonopterosBlock;
        boolean obelisk = owner.getBlock() instanceof SizedDecorBlock && owner.get(SizedDecorBlock.SIZE) == SizedDecorBlock.Size.LARGE;
        if (!dome && !obelisk && !(owner.getBlock() instanceof FountainBasinBlock)) return List.of();

        int radius = dome ? MonopterosGeometry.RADIUS : obelisk ? ObeliskPartsGeometry.RADIUS : FountainBasinGeometry.PART_RADIUS;
        int height = dome ? MonopterosGeometry.HEIGHT_CELLS : obelisk ? ObeliskPartsGeometry.HEIGHT : FountainBasinGeometry.MAX_PART_Y + 1;
        List<BlockPos> cells = new ArrayList<>();
        cells.add(anchor.toImmutable());
        for (int y = 0; y < height; y++) {
            for (int z = -radius; z <= radius; z++) {
                for (int x = -radius; x <= radius; x++) {
                    BlockPos pos = anchor.add(x, y, z);
                    BlockState part = world.getBlockState(pos);
                    if (isVisibleHelper(world,anchor,owner,pos,part)) {
                        cells.add(pos);
                    }
                }
            }
        }
        return List.copyOf(cells);
    }

    private static boolean isVisibleHelper(BlockView world,BlockPos anchor,BlockState owner,BlockPos pos,BlockState part) {
        return DecorAssemblyShapes.isOwnedHelper(part,pos,anchor,owner) && !part.getOutlineShape(world,pos).isEmpty();
    }
}
