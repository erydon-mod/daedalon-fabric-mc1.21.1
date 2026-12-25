package com.oliver.daedalon.block;

import com.oliver.daedalon.glaux.GlauxBlock;
import com.oliver.daedalon.glaux.GlauxShape;
import net.minecraft.block.Block;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

/** The same physical surface is available even when another block occupies a helper cell. */
public final class DecorAssemblyShapes {
    private static final Box FOUNTAIN_EXTENT = new Box(-2, 0, -2, 3, 7, 3);
    private static final Box WALL_LANTERN_EXTENT = new Box(-1, -1, -1, 2, 2, 2);

    private DecorAssemblyShapes() {}

    public static boolean isAssembly(BlockState state) {
        Block block = state.getBlock();
        return (block instanceof GlauxBlock && state.get(GlauxBlock.HALF) == DoubleBlockHalf.LOWER)
                || block instanceof CapitalBlock || block instanceof SizedDecorBlock || block instanceof LanternBlock
                || block instanceof MonopterosBlock || block instanceof FountainBasinBlock || block instanceof LouterionBasinBlock;
    }

    public static boolean isOwnedHelper(BlockState helper, BlockPos cell, BlockPos owner, BlockState ownerState) {
        Block block = ownerState.getBlock();
        if (block instanceof GlauxBlock) return cell.equals(owner.up()) && helper.isOf(block)
                && helper.get(GlauxBlock.HALF) == DoubleBlockHalf.UPPER
                && helper.get(GlauxBlock.FACING) == ownerState.get(GlauxBlock.FACING);
        if (block instanceof CapitalBlock) return ownerState.get(CapitalBlock.SIZE) == CapitalBlock.Size.DOUBLE
                && CapitalPartBlock.isOwnedBy(helper, cell, owner);
        if (block instanceof SizedDecorBlock) return ownerState.get(SizedDecorBlock.SIZE) == SizedDecorBlock.Size.LARGE
                && ObeliskPartBlock.isOwnedBy(helper, cell, owner);
        if (block instanceof MonopterosBlock) return MonopterosPartBlock.isOwnedBy(helper, cell, owner);
        if (block instanceof LanternBlock) return LanternPartBlock.isOwnedBy(helper, cell, owner)
                && LanternBlock.needsPart(ownerState, cell.getY() - owner.getY());
        if (!FountainBasinPartBlock.isOwnedBy(helper, cell, owner)) return false;
        return FountainBasinPartBlock.isLouterionPart(helper) ? LouterionBasinBlock.isLarge(ownerState)
                : block instanceof FountainBasinBlock;
    }

    public static Box bounds(BlockView world, BlockPos owner, BlockState state) {
        Block block = state.getBlock();
        if (block instanceof GlauxBlock) return GlauxShape.bounds(state.get(GlauxBlock.FACING));
        if (block instanceof FountainBasinBlock) return FOUNTAIN_EXTENT;
        if (block instanceof MonopterosBlock) {
            var size = state.get(MonopterosBlock.DIAMETER);
            double radius = size.metres * .5;
            return new Box(.5 - radius, 0, .5 - radius, .5 + radius, size.height, .5 + radius);
        }
        if (block instanceof CapitalBlock capital) return capital.renderedBounds(state);
        if (block instanceof SizedDecorBlock) return SizedDecorBlock.fullShape(state).getBoundingBox();
        if (block instanceof LouterionBasinBlock) return LouterionBasinBlock.fullCollisionShape(state).getBoundingBox();
        if (block instanceof LanternBlock lantern) {
            if (state.get(LanternBlock.MOUNT) == LanternBlock.Mount.WALL) return WALL_LANTERN_EXTENT;
            return LanternGeometry.fullShape(lantern.style(), state.get(LanternBlock.MOUNT), state.get(LanternBlock.SIZE),
                    state.get(LanternBlock.FACING), state.get(LanternBlock.CANOPY)).getBoundingBox();
        }
        throw new IllegalArgumentException("Expected a Daedalon assembly");
    }

    public static VoxelShape part(BlockView world, BlockPos owner, BlockState state, int x, int y, int z, boolean outline) {
        Block block = state.getBlock();
        if (block instanceof GlauxBlock) {
            if (y != 0 && y != 1) return VoxelShapes.empty();
            return DecorShapeCells.part(GlauxShape.get(y == 1, state.get(GlauxBlock.FACING)), x, 0, z);
        }
        if (block instanceof FountainBasinBlock) {
            if (Math.abs(x) > FountainBasinGeometry.PART_RADIUS || Math.abs(z) > FountainBasinGeometry.PART_RADIUS
                    || y < 0 || y > FountainBasinGeometry.MAX_PART_Y) return VoxelShapes.empty();
            return outline ? FountainBasinBlock.outlinePartShape(world, owner, state, x, y, z)
                    : FountainBasinBlock.collisionPartShape(world, owner, state, x, y, z);
        }
        if (block instanceof MonopterosBlock) {
            if (Math.abs(x) > MonopterosGeometry.RADIUS || Math.abs(z) > MonopterosGeometry.RADIUS
                    || y < 0 || y >= MonopterosGeometry.HEIGHT_CELLS) return VoxelShapes.empty();
            return MonopterosGeometry.part(state.get(MonopterosBlock.DIAMETER), x, y, z);
        }
        if (block instanceof SizedDecorBlock) return DecorShapeCells.part(SizedDecorBlock.fullShape(state), x, y, z);
        if (block instanceof CapitalBlock capital) return capital.shapeForCell(state, x, y, z);
        if (block instanceof LanternBlock lantern) {
            return DecorShapeCells.part(LanternGeometry.placedWhole(lantern.style(), state,
                    LanternSupport.offset(world, owner, state)), x, y, z);
        }
        if (block instanceof LouterionBasinBlock basin) {
            boolean wet = outline && state.get(LouterionBasinBlock.WATERLOGGED);
            if (LouterionBasinBlock.isLarge(state)) return basin.geometry.part(wet, x, y, z);
            return DecorShapeCells.part(basin.geometry.outline(false, wet), x, y, z);
        }
        return VoxelShapes.empty();
    }
}
