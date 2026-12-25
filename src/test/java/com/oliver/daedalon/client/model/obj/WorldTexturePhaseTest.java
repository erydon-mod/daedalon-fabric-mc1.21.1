package com.oliver.daedalon.client.model.obj;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WorldTexturePhaseTest {
    private static final float EPSILON = 1.0E-6F;

    @Test
    void detailedSurfaceKeepsOneSixBySixWindowAndSixOrigins() {
        WorldTexturePhase.Layout layout = WorldTexturePhase.detailedSurface();

        assertEquals(6, layout.sourceColumns());
        assertEquals(6, layout.sourceRows());
        assertEquals(6, layout.phaseCount());
        assertEquals(0.5F, layout.uScale(), EPSILON);
        assertEquals(1.0F, layout.vScale(), EPSILON);
        assertEquals(1.0F / 12.0F, layout.uStep(), EPSILON);
        assertEquals(5.0F / 12.0F, layout.maximumUOffset(), EPSILON);
        assertEquals(0.5F, layout.mapU(1.0F, 0), EPSILON);
        assertEquals(11.0F / 12.0F, layout.mapU(1.0F, 5), EPSILON);
        assertEquals(1.0F, layout.mapV(1.0F), EPSILON);
    }

    @Test
    void urnSurfaceRetainsFourByOneTextureDensity() {
        WorldTexturePhase.Layout layout = WorldTexturePhase.urnSurface();

        assertEquals(6, layout.phaseCount());
        assertEquals(1.0F / 3.0F, layout.uScale(), EPSILON);
        assertEquals(1.0F / 6.0F, layout.vScale(), EPSILON);
        assertEquals(0.25F, layout.mapU(0.75F, 0), EPSILON);
        assertEquals(2.0F / 3.0F, layout.mapU(0.75F, 5), EPSILON);
    }

    @Test
    void oneTileSurfaceSelectsOneRepeatTile() {
        WorldTexturePhase.Layout layout = WorldTexturePhase.blockSurface();

        assertEquals(6, layout.phaseCount());
        assertEquals(1.0F / 12.0F, layout.uScale(), EPSILON);
        assertEquals(1.0F / 6.0F, layout.vScale(), EPSILON);
        assertEquals(0.5F, layout.mapU(1.0F, 5), EPSILON);
    }

    @Test
    void phaseSelectionTracksWorldCoordinatesWithSixTilePeriod() {
        WorldTexturePhase.Layout layout = WorldTexturePhase.detailedSurface();

        assertEquals(0, layout.index(0, 0, 0));
        assertEquals(1, layout.index(1, 0, 0));
        assertEquals(5, layout.index(0, 1, 0));
        assertEquals(1, layout.index(0, 0, 1));
        assertEquals(5, layout.index(-1, 0, 0));
        assertEquals(0, layout.index(6, 0, 0));
    }

    @Test
    void independentCarvingsSampleSixDifferentNonAdjacentColumns() {
        int[] coordinates = {-3, -2, -1, 0, 1, 2};
        for (int a : coordinates) {
            for (int b : coordinates) {
                assertCarvingRun(i -> WorldTexturePhase.carvingOrigin(i, a, b));
                assertCarvingRun(i -> WorldTexturePhase.carvingOrigin(a, i, b));
                assertCarvingRun(i -> WorldTexturePhase.carvingOrigin(a, b, i));
            }
        }
        assertEquals(0, WorldTexturePhase.carvingOrigin(0, 0, 0));
    }

    private static void assertCarvingRun(java.util.function.IntUnaryOperator columnAt) {
        var origins = new java.util.HashSet<Integer>();
        for (int i = -3; i < 3; i++) {
            int column = columnAt.applyAsInt(i);
            origins.add(column);
            int distance = Math.floorMod(columnAt.applyAsInt(i + 1) - column, 6);
            assertTrue(distance >= 2 && distance <= 4);
            assertEquals(column, columnAt.applyAsInt(i + 6));
        }
        assertEquals(java.util.Set.of(0, 1, 2, 3, 4, 5), origins);
    }

    @Test
    void diagonalCarvingsVaryInBothDirectionsAcrossTheRepeat() {
        for (int dz : new int[]{-1, 1}) {
            int repeatedPairs = 0;
            int constantRows = 0;
            for (int offset = 0; offset < 6; offset++) {
                int repeated = 0;
                for (int x = -3; x < 3; x++) {
                    int z = x * dz + offset;
                    if (WorldTexturePhase.carvingOrigin(x, -7, z)
                            == WorldTexturePhase.carvingOrigin(x + 1, -7, z + dz)) repeated++;
                }
                if (repeated == 6) constantRows++;
                repeatedPairs += repeated;
            }
            // The old x-y+z rule repeated all 36 pairs along one diagonal.
            assertTrue(repeatedPairs <= 12);
            assertTrue(constantRows <= 1);
        }
    }

    @Test
    void phaseCannotEscapeTheExpandedSprite() {
        WorldTexturePhase.Layout layout = WorldTexturePhase.detailedSurface();

        assertThrows(IllegalArgumentException.class, () -> layout.mapU(0.0F, -1));
        assertThrows(IllegalArgumentException.class, () -> layout.mapU(0.0F, 6));
    }
}
