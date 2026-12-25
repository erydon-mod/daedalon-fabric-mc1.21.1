package com.oliver.daedalon.block;

import net.minecraft.util.math.Direction;

public final class SpartanStatueBlock extends StatueBlock {
    /* Centre of the two-foot footprint in the fitted three-block source mesh. */
    public static final float MODEL_SUPPORT_CENTER_X = 0.41134763F;
    public static final float MODEL_SUPPORT_CENTER_Z = -0.14984404F;
    public static final float MODEL_GROUND_CONTACT_Y = 0.0625F;

    private static final Profile PROFILE = createProfile(
            Direction.EAST,
            MODEL_SUPPORT_CENTER_X,
            MODEL_GROUND_CONTACT_Y,
            MODEL_SUPPORT_CENTER_Z,
            "statue_spartan_promachos"
    );

    public SpartanStatueBlock(Settings settings) {
        super(settings, PROFILE);
    }

    public static int rotationStepsFromEast(Direction facing) {
        return rotationSteps(Direction.EAST, facing);
    }
}
