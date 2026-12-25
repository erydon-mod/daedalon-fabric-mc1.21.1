package com.oliver.daedalon.block;

import net.minecraft.util.math.Direction;
import net.minecraft.util.StringIdentifiable;

/** Automatically fitted, shallow collars for ERYDON's non-circular columns. */
public enum CapitalTransition implements StringIdentifiable {
    NONE("none", 0.0),
    SQUARE("square", 1.0),
    GOTHIC("gothic", 14.0 / 16.0),
    SQUARE_SHAFT("square_shaft", 11.0 / 16.0),
    GOTHIC_SHAFT("gothic_shaft", 11.8496003069 / 16.0),
    PILASTER_NORTH("pilaster_north", 0.0, Direction.NORTH),
    PILASTER_EAST("pilaster_east", 0.0, Direction.EAST),
    PILASTER_SOUTH("pilaster_south", 0.0, Direction.SOUTH),
    PILASTER_WEST("pilaster_west", 0.0, Direction.WEST),
    SQUARE_SHAFT_DIAGONAL("square_shaft_diagonal", 11.0 / 16.0),
    GOTHIC_SHAFT_DIAGONAL("gothic_shaft_diagonal", 11.8496003069 / 16.0);

    public static final double HEIGHT = 2.0 / 16.0;
    public static final double JOIN_DIAMETER = 11.5 / 16.0;
    private final String id;
    private final double baseWidth;

    private final Direction facing;

    CapitalTransition(String id, double baseWidth) {
        this(id, baseWidth, null);
    }

    CapitalTransition(String id, double baseWidth, Direction facing) {
        this.facing = facing;
        this.id = id;
        this.baseWidth = baseWidth;
    }

    public boolean isPilaster() { return facing != null; }

    /** Only the collar follows the shaft outline. The carving keeps its own orientation. */
    public CapitalTransition straightProfile() {
        return switch (this) {
            case SQUARE_SHAFT_DIAGONAL -> SQUARE_SHAFT;
            case GOTHIC_SHAFT_DIAGONAL -> GOTHIC_SHAFT;
            default -> this;
        };
    }

    CapitalTransition turnedShaft() {
        return switch (this) {
            case SQUARE_SHAFT -> SQUARE_SHAFT_DIAGONAL;
            case GOTHIC_SHAFT -> GOTHIC_SHAFT_DIAGONAL;
            default -> this;
        };
    }

    /** Align on a shaft turn, never on a repeated support refresh or a carving edit. */
    CapitalOrientation fitOrientation(CapitalTransition previous, CapitalOrientation carving) {
        if (isDiagonalShaft() == previous.isDiagonalShaft()) return carving;
        if (!isDiagonalShaft() && this != SQUARE_SHAFT && this != GOTHIC_SHAFT) return carving;
        return carving.withinQuadrant(isDiagonalShaft());
    }

    private boolean isDiagonalShaft() {
        return this == SQUARE_SHAFT_DIAGONAL || this == GOTHIC_SHAFT_DIAGONAL;
    }

    /** World direction of the outward curve, or null for a full capital. */
    public Direction pilasterFacing() { return facing; }

    static CapitalTransition pilaster(Direction facing) {
        return switch (facing) {
            case NORTH -> PILASTER_NORTH;
            case EAST -> PILASTER_EAST;
            case SOUTH -> PILASTER_SOUTH;
            case WEST -> PILASTER_WEST;
            default -> NONE;
        };
    }

    @Override public String asString() { return id; }
    public double baseWidth() { return baseWidth; }
    public CapitalTransitionProfile profile() { return CapitalTransitionProfile.forTransition(this); }
    public CapitalTransitionProfile profile(CapitalBlock.Size size) { return CapitalTransitionProfile.forTransition(this, size); }

    /** Loft shared by the rendered collar and its physical sections. */
    public double[][][] rings(CapitalBlock.Size size) {
        double scale = size == CapitalBlock.Size.DOUBLE ? 2 : 1;
        double centre = scale * 0.5;
        double radius = CapitalTransition.JOIN_DIAMETER * scale * 0.5;
        var profile = profile(size);
        double[][][] rings = new double[3][profile.size()][3];
        for (int i = 0; i < profile.size(); i++) {
            double angle = profile.angle(i);
            double x = Math.cos(angle), z = Math.sin(angle);
            rings[0][i] = new double[]{profile.x(i) * scale, 0, profile.z(i) * scale};
            rings[1][i] = new double[]{profile.x(i) * scale, scale / 32, profile.z(i) * scale};
            rings[2][i] = new double[]{centre + x * radius, CapitalTransition.HEIGHT * scale, centre + z * radius};
        }
        return rings;
    }
}
