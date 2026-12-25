package com.oliver.daedalon.block;

import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.ArrayVoxelShape;
import net.minecraft.util.shape.BitSetVoxelSet;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.ArrayList;
import java.util.List;

/** Radial stone bands for the freestanding basins. Both sizes share the same profile. */
final class LouterionBasinGeometry {
    static final double SMALL_HEIGHT = 0.958789790D;
    private static final double HALF_DEPTH = 0.499602787D;
    private static final int HORIZONTAL_STEPS = 48;
    private static final int PART_COUNT = 18;
    // Upper Y, conservative exterior radius, and clear interior radius in Small block units.
    private static final double[][] BANDS = {
            {.058, .256, 0}, {.083, .251, 0}, {.124, .205, 0}, {.149, .189, 0},
            {.170, .147, 0}, {.255, .116, 0}, {.310, .138, 0}, {.450, .151, 0},
            {.510, .135, 0}, {.635, .102, 0}, {.662, .095, 0}, {.715, .119, 0},
            {.744, .123, 0}, {.780, .148, 0}, {.795, .226, 0}, {.810, .305, 0},
            {.827, .374, 0}, {.846, .420, 0}, {.871, .453, 0}, {.896, .466, 0},
            {.900, .468, .265}, {.910, .471, .333}, {.925, .497, .376},
            {.951, .501, .402}, {SMALL_HEIGHT, .496, .423},
    };

    static final LouterionBasinGeometry LOUTERION = new LouterionBasinGeometry(
            BANDS, HALF_DEPTH, List.of(FountainWaterShape.LOUTERION));

    // Pege has a central stem inside both bowls. The optional fourth value
    // keeps that core solid while leaving the surrounding water accessible.
    static final LouterionBasinGeometry PEGE = new LouterionBasinGeometry(new double[][] {
            {.058, .268, 0}, {.103, .231, 0}, {.115, .217, 0}, {.155, .165, 0},
            {.218, .155, 0}, {.251, .151, 0}, {.294, .128, 0}, {.315, .103, 0},
            {.350, .155, 0}, {.361, .223, 0}, {.388, .312, 0}, {.425, .390, 0},
            {.464, .439, 0}, {.470, .446, .155, .155}, {.476, .449, .255, .125},
            {.500, .461, .273, .111}, {.518, .475, .345, .102},
            {.534, .475, .374, .102}, {.550, .494, .400, .101},
            {.566, .500, .412, .081}, {.582, .500, .425, .072},
            {.594, .500, .436, .068}, {.650, .064, 0}, {.687, .077, 0},
            {.709, .083, 0}, {.726, .135, 0}, {.748, .199, 0}, {.779, .247, 0},
            {.783, .250, 0}, {.789, .255, .084, .084}, {.798, .261, .143, .065},
            {.822, .272, .161, .056}, {.833, .288, .210, .048},
            {.850, .294, .220, .043}, {.865, .294, .236, .035},
            {.875, .292, .246, .054}, {.926, .064, 0}, {.957, .053, 0}, {.975, .024, 0},
    }, .5, List.of(FountainWaterShape.PEGE_LOWER, FountainWaterShape.PEGE_UPPER));

    final List<FountainWaterShape> surfaces;
    final List<BlockPos> largeOffsets;
    private final Profile small;
    private final Profile large;
    private final VoxelShape[] largeCollisionParts;
    private final VoxelShape[] largeWetOutlineParts;

    private LouterionBasinGeometry(double[][] bands, double halfDepth, List<FountainWaterShape> surfaces) {
        this.surfaces = surfaces;
        small = createProfile(1.0D, bands, halfDepth);
        large = createProfile(2.0D, bands, halfDepth);
        largeCollisionParts = split(large.stone());
        largeWetOutlineParts = split(large.wetOutline());
        largeOffsets = occupiedOffsets();
    }

    VoxelShape collision(boolean isLarge) {
        return (isLarge ? large : small).stone();
    }

    VoxelShape outline(boolean isLarge, boolean wet) {
        Profile profile = isLarge ? large : small;
        return wet ? profile.wetOutline() : profile.stone();
    }

    VoxelShape part(boolean wetOutline, int x, int y, int z) {
        if (x < -1 || x > 1 || y < 0 || y > 1 || z < -1 || z > 1) return VoxelShapes.empty();
        return (wetOutline ? largeWetOutlineParts : largeCollisionParts)[partIndex(x, y, z)];
    }

    private Profile createProfile(double scale, double[][] bands, double halfDepth) {
        double[] xGrid = horizontalGrid(0.5D, scale);
        double[] zGrid = horizontalGrid(halfDepth, scale);
        double[] yGrid = new double[bands.length + 1];
        BitSetVoxelSet stone = new BitSetVoxelSet(HORIZONTAL_STEPS, bands.length, HORIZONTAL_STEPS);
        for (int y = 0; y < bands.length; y++) {
            double[] band = bands[y];
            yGrid[y + 1] = band[0] * scale;
            double outer = band[1] * scale;
            double inner = band[2] * scale;
            double core = band.length > 3 ? band[3] * scale : 0;
            for (int x = 0; x < HORIZONTAL_STEPS; x++) {
                double xNear = nearCenter(xGrid, x);
                double xFar = farFromCenter(xGrid, x);
                for (int z = 0; z < HORIZONTAL_STEPS; z++) {
                    double zNear = nearCenter(zGrid, z);
                    double zFar = farFromCenter(zGrid, z);
                    double nearSquared = xNear * xNear + zNear * zNear;
                    if (nearSquared < outer * outer
                            && (nearSquared < core * core || xFar * xFar + zFar * zFar > inner * inner)) {
                        stone.set(x, y, z);
                    }
                }
            }
        }
        VoxelShape shell = new RadialVoxels(stone, xGrid, yGrid, zGrid);
        VoxelShape wetOutline = shell;
        for (FountainWaterShape water : surfaces) {
            double level = water.surfaceY() * scale;
            wetOutline = VoxelShapes.combine(wetOutline,
                    water.prism(scale, level - scale / 128.0D, level, true), BooleanBiFunction.OR);
        }
        return new Profile(shell, wetOutline);
    }

    private static double[] horizontalGrid(double halfExtent, double scale) {
        double[] grid = new double[HORIZONTAL_STEPS + 1];
        for (int step = 0; step <= HORIZONTAL_STEPS; step++) {
            grid[step] = 0.5D + scale * halfExtent * (2.0D * step / HORIZONTAL_STEPS - 1.0D);
        }
        return grid;
    }

    private static double nearCenter(double[] grid, int i) {
        return Math.min(Math.abs(grid[i] - 0.5D), Math.abs(grid[i + 1] - 0.5D));
    }

    private static double farFromCenter(double[] grid, int i) {
        return Math.max(Math.abs(grid[i] - 0.5D), Math.abs(grid[i + 1] - 0.5D));
    }

    private static VoxelShape[] split(VoxelShape whole) {
        VoxelShape[] result = new VoxelShape[PART_COUNT];
        for (int y = 0; y < 2; y++) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    result[partIndex(x, y, z)] = FountainBasinGeometry.clipToPart(whole, x, y, z);
                }
            }
        }
        return result;
    }

    private List<BlockPos> occupiedOffsets() {
        List<BlockPos> offsets = new ArrayList<>(PART_COUNT - 1);
        for (int y = 0; y < 2; y++) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    if ((x != 0 || y != 0 || z != 0) && !part(true, x, y, z).isEmpty()) {
                        offsets.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return List.copyOf(offsets);
    }

    private static int partIndex(int x, int y, int z) {
        return y * 9 + (z + 1) * 3 + x + 1;
    }

    private record Profile(VoxelShape stone, VoxelShape wetOutline) { }

    // Expose Minecraft's irregular-height voxel constructor without repeating shape unions for every band.
    private static final class RadialVoxels extends ArrayVoxelShape {
        private RadialVoxels(BitSetVoxelSet set, double[] x, double[] y, double[] z) {
            super(set, x, y, z);
        }
    }
}
