package com.oliver.daedalon.block;

import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import com.oliver.daedalon.glaux.GlauxRegistry;
import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/** Validate both sides of a resize before the owner's existing callbacks touch any helper cells. */
public final class OptionFootprint {
    private OptionFootprint() {}

    private static boolean editable(ServerPlayerEntity player, BlockPos pos) {
        var world = player.getServerWorld();
        return !world.isOutOfHeightLimit(pos) && world.isChunkLoaded(pos) && world.getWorldBorder().contains(pos)
                && player.canModifyAt(world, pos) && world.canPlayerModifyAt(player, pos);
    }

    public static boolean permits(ServerPlayerEntity player, BlockPos pos, BlockState old, BlockState next) {
        if (!editable(player, pos)) return false;
        var world = player.getServerWorld();
        var block = old.getBlock();
        if (block instanceof CapitalBlock capital) {
            if (old.get(CapitalBlock.SIZE) == next.get(CapitalBlock.SIZE)) return true;
            if (!capital.canChangeSize(world, pos, next)) return false;
            for (BlockPos cell : BlockPos.iterate(pos, pos.add(1, 1, 1))) if (!editable(player, cell)) return false;
        } else if (block instanceof LanternBlock) {
            if (!LanternBlock.canOccupy(world, pos, next)) return false;
            for (var cell : LanternPlacement.assemblyCells(world, pos)) if (!editable(player, cell)) return false;
            if (LanternBlock.needsUpperPart(next) && !editable(player, pos.up())) return false;
            if (LanternBlock.needsLowerPart(next) && !editable(player, pos.down())) return false;
        } else if (block instanceof MonopterosBlock) {
            if (!MonopterosBlock.canOccupy(world, pos, next)) return false;
            for (BlockPos offset : MonopterosGeometry.offsets(next.get(MonopterosBlock.DIAMETER)))
                if (!editable(player, pos.add(offset))) return false;
            // The owner also retires cells from the previous roof and legacy ornament.
            for (BlockPos cell : BlockPos.iterate(pos.add(-4, 0, -4), pos.add(4, 5, 4))) {
                if (!world.isChunkLoaded(cell)) return false;
                if (MonopterosPartBlock.isOwnedBy(world.getBlockState(cell), cell, pos) && !editable(player, cell))
                    return false;
            }
        } else if (block instanceof SizedDecorBlock) {
            if (!SizedDecorBlock.canChangeSize(world, pos, next)) return false;
            if (old.get(SizedDecorBlock.SIZE) == SizedDecorBlock.Size.LARGE
                    || next.get(SizedDecorBlock.SIZE) == SizedDecorBlock.Size.LARGE) {
                for (var offset : ObeliskPartsGeometry.offsets()) if (!editable(player, pos.add(offset))) return false;
            }
        } else if (block instanceof FinialBlock finial) {
            return finial.canPlaceAt(next, world, pos);
        } else if (block instanceof LouterionBasinBlock basin) {
            if (!basin.canPlaceAt(next, world, pos)) return false;
            if (LouterionBasinBlock.isLarge(old) || LouterionBasinBlock.isLarge(next)) {
                for (var offset : LouterionBasinBlock.geometry(next).largeOffsets)
                    if (!editable(player, pos.add(offset))) return false;
            }
        } else if (block instanceof FountainBasinBlock basin) {
            if (!(world.getBlockEntity(pos) instanceof FountainBasinBlockEntity assembly)) return false;
            var layout = assembly.layout(next);
            int radius = FountainBasinGeometry.PART_RADIUS;
            for (var offset : BlockPos.iterate(-radius, 0, -radius, radius, FountainBasinGeometry.MAX_PART_Y, radius)) {
                BlockPos cell = pos.add(offset);
                if (!world.isChunkLoaded(cell)) return false;
                boolean owned = FountainBasinPartBlock.isOwnedBy(world.getBlockState(cell), cell, pos);
                if ((owned || !layout.outlinePartShape(offset.getX(), offset.getY(), offset.getZ()).isEmpty())
                        && !editable(player, cell)) return false;
            }
            return basin.canChangeSize(world, pos, next);
        } else if (GlauxRegistry.isGlaux(old)) {
            return editable(player, pos.up()) && GlauxRegistry.isGlaux(world.getBlockState(pos.up()));
        }
        return true;
    }
}
