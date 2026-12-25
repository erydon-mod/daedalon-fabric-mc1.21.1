package com.oliver.daedalon.block;

import java.util.List;

/** Shared dimensions for the entasis mesh, selection and collision. */
public final class EntasisProfile {
    public static final int STRAIGHT = 0;
    public static final int MAX_TAPER_BLOCKS = 8;
    public static final int MAX_SLICE = MAX_TAPER_BLOCKS * (MAX_TAPER_BLOCKS + 1) / 2;
    public static final double FULL_RADIUS = 15.0 / 32;
    public static final double TOP_RADIUS = CapitalTransition.JOIN_DIAMETER / 2;
    public static final double PLINTH_HALF_WIDTH = 7.9375 / 16;
    public static final double PLINTH_HEIGHT = 2.0 / 16;
    public static final double MOULDING_TOP = 5.625 / 16;

    public record MouldingRing(double height, double radius) { }

    // Two rounded bands around a cove, scaled to the space above the square foot.
    // Each variant preserves their relief and meets the shaft at the top ring.
    public static final List<MouldingRing> MOULDING = List.of(
            new MouldingRing(PLINTH_HEIGHT, 7.70 / 16),
            new MouldingRing(2.20 / 16, 7.83 / 16),
            new MouldingRing(2.50 / 16, 7.83 / 16),
            new MouldingRing(2.75 / 16, 7.64 / 16),
            new MouldingRing(3.25 / 16, 7.24 / 16),
            new MouldingRing(4.00 / 16, 7.14 / 16),
            new MouldingRing(4.50 / 16, 7.31 / 16),
            new MouldingRing(4.90 / 16, 7.62 / 16),
            new MouldingRing(5.10 / 16, 7.72 / 16),
            new MouldingRing(5.35 / 16, 7.67 / 16),
            new MouldingRing(MOULDING_TOP, FULL_RADIUS));

    private static final int[] LENGTHS = new int[MAX_SLICE + 1];
    private static final int[] OFFSETS = new int[MAX_SLICE + 1];

    static {
        for (int length = 1; length <= MAX_TAPER_BLOCKS; length++) {
            for (int offset = 0; offset < length; offset++) {
                int slice = slice(length, offset);
                LENGTHS[slice] = length;
                OFFSETS[slice] = offset;
            }
        }
    }

    private EntasisProfile() { }

    /** The offset counts upwards from the start of this taper. */
    public static int slice(int taperBlocks, int offset) {
        return taperBlocks * (taperBlocks - 1) / 2 + 1 + offset;
    }

    public static boolean isTop(int slice) {
        return slice != STRAIGHT && OFFSETS[slice] + 1 == LENGTHS[slice];
    }

    public static double radius(int slice, double localY) {
        if (slice == STRAIGHT) return FULL_RADIUS;
        double progress = (OFFSETS[slice] + localY) / LENGTHS[slice];
        return FULL_RADIUS + (TOP_RADIUS - FULL_RADIUS) * progress * progress;
    }

    public static double radiusSlope(int slice, double localY) {
        if (slice == STRAIGHT) return 0;
        int length = LENGTHS[slice];
        return 2 * (TOP_RADIUS - FULL_RADIUS) * (OFFSETS[slice] + localY) / (length * length);
    }

    /** Radius at full shaft width, before the narrower variants adjust the relief. */
    public static double baseRadius(double localY) {
        if (localY < PLINTH_HEIGHT || localY > MOULDING_TOP) return 0;
        for (int i = 1; i < MOULDING.size(); i++) {
            MouldingRing upper = MOULDING.get(i);
            if (localY <= upper.height()) {
                MouldingRing lower = MOULDING.get(i - 1);
                double progress = (localY - lower.height()) / (upper.height() - lower.height());
                return lower.radius() + (upper.radius() - lower.radius()) * progress;
            }
        }
        return FULL_RADIUS;
    }
}
