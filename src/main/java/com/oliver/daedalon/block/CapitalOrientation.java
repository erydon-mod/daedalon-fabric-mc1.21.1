package com.oliver.daedalon.block;

import net.minecraft.util.StringIdentifiable;

/** Visual turns of the same capital mesh, clockwise around its vertical centre. */
public enum CapitalOrientation implements StringIdentifiable {
    STRAIGHT("straight", 0, 1.0F, 0.0F),
    DIAGONAL("diagonal", 45, diagonal(), diagonal()),
    STRAIGHT_90("straight_90", 90, 0.0F, 1.0F),
    DIAGONAL_135("diagonal_135", 135, -diagonal(), diagonal()),
    STRAIGHT_180("straight_180", 180, -1.0F, 0.0F),
    DIAGONAL_225("diagonal_225", 225, -diagonal(), -diagonal()),
    STRAIGHT_270("straight_270", 270, 0.0F, -1.0F),
    DIAGONAL_315("diagonal_315", 315, diagonal(), -diagonal());

    private static final CapitalOrientation[] TURNS = values();
    private final String id;
    public final int degrees;
    public final float cosine;
    public final float sine;

    CapitalOrientation(String id, int degrees, float cosine, float sine) {
        this.id = id;
        this.degrees = degrees;
        this.cosine = cosine;
        this.sine = sine;
    }

    private static float diagonal() { return (float) Math.sqrt(0.5); }

    @Override
    public String asString() { return id; }

    public CapitalOrientation turn(int degrees, boolean ionic) {
        return TURNS[Math.floorMod(this.degrees + degrees, ionic ? 360 : 90) / 45];
    }

    CapitalOrientation withinQuadrant(boolean diagonal) {
        return TURNS[2 * (degrees / 90) + (diagonal ? 1 : 0)];
    }
}
