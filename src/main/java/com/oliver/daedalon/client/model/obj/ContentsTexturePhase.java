package com.oliver.daedalon.client.model.obj;

import net.minecraft.util.math.BlockPos;

/** Sub-tile offsets for the single repeatable water and soil sprites. */
final class ContentsTexturePhase {
    static final int COUNT = 4;

    private ContentsTexturePhase() { }

    static int at(BlockPos pos) {
        return Math.floorMod(pos.getX() - pos.getY() + pos.getZ(), COUNT);
    }

    static float offset(int phase) {
        return phase / (float) COUNT;
    }
}
