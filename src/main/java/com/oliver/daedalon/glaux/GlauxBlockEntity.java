package com.oliver.daedalon.glaux;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/** No server tick, transcript or player information is stored on the sculpture. */
public final class GlauxBlockEntity extends BlockEntity {
    // Covers the off-centre head throughout its turn, tilt and feather poses.
    public static final Box HEAD_RENDER_BOUNDS = new Box(-.40, 1.14, -.40, 1.40, 2.12, 1.40);

    private final Box renderBounds;
    public GlauxBlockEntity(BlockPos pos, BlockState state) {
        super(GlauxRegistry.blockEntityType(), pos, state);
        renderBounds = HEAD_RENDER_BOUNDS.offset(pos);
    }
    public Box renderBounds(){return renderBounds;}
}
