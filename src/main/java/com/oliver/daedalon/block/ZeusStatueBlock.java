package com.oliver.daedalon.block;

import net.minecraft.util.math.Direction;

/** A south-authored, pedestal-supported Zeus statue. */
public final class ZeusStatueBlock extends StatueBlock {
    public static final float MODEL_SUPPORT_CENTER_X = 0.5041394F;
    public static final float MODEL_SUPPORT_CENTER_Z = 0.4360307F;
    public static final float MODEL_GROUND_CONTACT_Y = 0.0F;


    private static final Profile PROFILE = createProfile(
            Direction.SOUTH,
            MODEL_SUPPORT_CENTER_X,
            MODEL_GROUND_CONTACT_Y,
            MODEL_SUPPORT_CENTER_Z,
            "zeus_statue"
    );

    public ZeusStatueBlock(Settings settings) {
        super(settings, PROFILE);
    }
}
