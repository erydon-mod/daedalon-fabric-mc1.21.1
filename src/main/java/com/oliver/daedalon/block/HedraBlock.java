package com.oliver.daedalon.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** Symmetrical bench with four debug-stick axes and shared, pre-sized meshes. */
public final class HedraBlock extends BenchBlock {
    public static final EnumProperty<HedraOrientation> ORIENTATION =
            EnumProperty.of("orientation", HedraOrientation.class);
    public static final double HEIGHT = 0.6;
    public static final double DEPTH = 0.517058;
    public HedraBlock(Settings settings) {
        super(settings, "hedra");
        setDefaultState(getDefaultState().with(ORIENTATION, HedraOrientation.STRAIGHT));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(ORIENTATION);
    }

    /** Retain saved cardinal facings, including structure rotations, without extra debug choices. */
    public static int eighthTurns(BlockState state) {
        return Math.floorMod(rotationStepsFromSouth(state.get(FACING)) * 2
                + state.get(ORIENTATION).eighthTurns, 4);
    }

    public static HedraOrientation orientation(BlockState state) {
        return HedraOrientation.fromEighthTurns(eighthTurns(state));
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        BlockState placed = super.getPlacementState(context);
        return context.getPlayer() == null ? placed
                : withOrientation(placed, HedraOrientation.fromPlayerYaw(context.getPlayer().getYaw()));
    }

    /** A debug edit selects one absolute axis, independent of the legacy facing. */
    public static BlockState withOrientation(BlockState state, HedraOrientation orientation) {
        return state.with(FACING, Direction.SOUTH).with(ORIENTATION, orientation);
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        // Reflection reverses a diagonal half-turn. FACING retains that result
        // for copied builds; it is deliberately not another player control.
        Direction reflected = mirror.getRotation(state.get(FACING)).rotate(state.get(FACING));
        if ((state.get(ORIENTATION).eighthTurns & 1) != 0 && mirror != BlockMirror.NONE) {
            reflected = reflected.rotateYCounterclockwise();
        }
        return state.with(FACING, reflected);
    }

    @Override
    protected int turns(BlockState state) {
        return eighthTurns(state);
    }
}
