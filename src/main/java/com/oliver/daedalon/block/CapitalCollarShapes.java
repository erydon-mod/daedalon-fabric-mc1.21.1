package com.oliver.daedalon.block;

import net.minecraft.util.shape.ArrayVoxelShape;
import net.minecraft.util.shape.BitSetVoxelSet;
import net.minecraft.util.shape.VoxelShape;

/** The rendered shaft perimeter rises vertically, then tapers to the circular carving. */
final class CapitalCollarShapes {
    private static final int GRID = 32;
    private static final int BANDS = 4;
    private static final VoxelShape[][] SHAPES = create();

    private CapitalCollarShapes() {}

    static VoxelShape shape(CapitalTransition transition, CapitalBlock.Size size) {
        return SHAPES[transition.ordinal()][size.ordinal()];
    }

    private static VoxelShape[][] create() {
        var shapes = new VoxelShape[CapitalTransition.values().length][CapitalBlock.Size.values().length];
        for (var transition : CapitalTransition.values()) {
            if (transition == CapitalTransition.NONE) continue;
            for (var size : CapitalBlock.Size.values()) shapes[transition.ordinal()][size.ordinal()] = build(transition, size);
        }
        return shapes;
    }

    private static VoxelShape build(CapitalTransition transition, CapitalBlock.Size size) {
        if (transition.isPilaster()) return size == CapitalBlock.Size.STANDARD
                ? CapitalPilaster.neckShape(transition.pilasterFacing(), GRID) : net.minecraft.util.shape.VoxelShapes.empty();
        double[][][] rings = transition.rings(size);
        double span = size == CapitalBlock.Size.DOUBLE ? 2 : 1;
        double[] axis = new double[GRID + 1];
        double[] heights = new double[BANDS + 1];
        for (int i = 0; i <= GRID; i++) axis[i] = span * i / GRID;
        for (int i = 0; i <= BANDS; i++) heights[i] = span * CapitalTransition.HEIGHT * i / BANDS;
        var occupied = new BitSetVoxelSet(GRID, BANDS, GRID);
        for (int y = 0; y < BANDS; y++) {
            double sample = (heights[y] + heights[y + 1]) * .5;
            double t = Math.max(0, (sample - rings[1][0][1]) / (rings[2][0][1] - rings[1][0][1]));
            double[][] section = new double[rings[0].length][2];
            for (int i = 0; i < section.length; i++) {
                section[i][0] = rings[1][i][0] + t * (rings[2][i][0] - rings[1][i][0]);
                section[i][1] = rings[1][i][2] + t * (rings[2][i][2] - rings[1][i][2]);
            }
            for (int x = 0; x < GRID; x++) for (int z = 0; z < GRID; z++) {
                if (contains(section, (axis[x] + axis[x+1]) * .5, (axis[z] + axis[z+1]) * .5)) occupied.set(x, y, z);
            }
        }
        return new Collar(occupied, axis, heights);
    }

    private static boolean contains(double[][] polygon, double x, double z) {
        boolean inside = false;
        for (int i = 0, j = polygon.length - 1; i < polygon.length; j = i++) {
            double[] a = polygon[i], b = polygon[j];
            if ((a[1] > z) != (b[1] > z) && x < a[0] + (z - a[1]) * (b[0] - a[0]) / (b[1] - a[1])) inside = !inside;
        }
        return inside;
    }

    private static final class Collar extends ArrayVoxelShape {
        Collar(BitSetVoxelSet cells, double[] horizontal, double[] heights) { super(cells, horizontal, heights, horizontal); }
    }
}
