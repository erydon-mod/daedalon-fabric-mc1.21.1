package com.oliver.daedalon.client.model.obj;

import net.minecraft.util.math.BlockPos;

/** Optional access to the full lighting snapshot used for overhanging décor. */
public interface DecorLightView {
    /** Returns the block and sky levels in the low and high nibbles, or -1 outside the snapshot. */
    int daedalon$packedLight(BlockPos pos);
}
