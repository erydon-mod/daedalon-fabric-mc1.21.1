package com.oliver.daedalon.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** Curved bench with proportional width/depth and a fixed one-metre height. */
public final class ExedraBlock extends BenchBlock {
    public static final EnumProperty<DecorOrientation> ORIENTATION = DecorOrientation.PROPERTY;
    public static final double HEIGHT = 1.0;
    public static final double DEPTH_PER_WIDTH = 1.013337 / 1.89977;
    public ExedraBlock(Settings settings) {
        super(settings, "exedra");
        setDefaultState(getDefaultState().with(ORIENTATION, DecorOrientation.STRAIGHT));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(ORIENTATION);
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.with(FACING, state.get(ORIENTATION).mirrorFacing(state.get(FACING), mirror));
    }

    @Override
    protected int turns(BlockState state) {
        return super.turns(state) + state.get(ORIENTATION).ordinal();
    }
}
