package com.oliver.daedalon.block;

/** Measured cavity section at 0.90m; shared by earth and contained water. */
public record AnthophorosFillProfile(int width, float halfWidth, float halfDepth, float surfaceY) {
    public static final int TILE_PIXELS = 64;
    public static final int ATLAS_MIP_LEVELS = 4;
    private static final AnthophorosFillProfile[] PROFILES = {
            new AnthophorosFillProfile(2, .826F, .420F, .900F),
            new AnthophorosFillProfile(3, 1.326F, .420F, .900F),
            new AnthophorosFillProfile(4, 1.826F, .420F, .900F)
    };

    public static AnthophorosFillProfile forWidth(int width) {
        if (width < 2 || width > 4) throw new IllegalArgumentException("Planter width must be 2, 3 or 4");
        return PROFILES[width - 2];
    }

    public int firstTileIndex(float offset) {
        return (int) Math.floor(.5F + offset - halfWidth);
    }

    public int lastTileIndex(float offset) {
        return (int) Math.ceil(.5F + offset + halfWidth) - 1;
    }

    public int tileCount() {
        return lastTileIndex(0) - firstTileIndex(0) + 1;
    }

    public float tileMinX(int tileIndex, float offset) {
        return Math.max(-halfWidth, tileIndex - .5F - offset);
    }

    public float tileMaxX(int tileIndex, float offset) {
        return Math.min(halfWidth, tileIndex + .5F - offset);
    }

    /** Each strip remains in 0..1; resetting at its boundary never crosses the atlas. */
    public float textureU(float localX, int tileIndex, float offset) {
        return .5F + localX + offset - tileIndex;
    }

    public float textureV(float localZ) {
        return .5F + localZ;
    }

    /** The original centred placement remains the phase-zero profile. */
    public int firstTileIndex() { return firstTileIndex(0); }
    public int lastTileIndex() { return lastTileIndex(0); }
    public float tileMinX(int tileIndex) { return tileMinX(tileIndex, 0); }
    public float tileMaxX(int tileIndex) { return tileMaxX(tileIndex, 0); }
    public float textureU(float localX, int tileIndex) { return textureU(localX, tileIndex, 0); }
}
