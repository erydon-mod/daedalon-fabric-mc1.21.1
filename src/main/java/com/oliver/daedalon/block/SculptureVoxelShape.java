package com.oliver.daedalon.block;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.util.shape.ArrayVoxelShape;
import net.minecraft.util.shape.BitSetVoxelSet;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.Arrays;
import java.util.BitSet;

/** A posed mesh shares its compact cell layout, box indices and outline indices across sizes and finishes. */
final class SculptureVoxelShape extends ArrayVoxelShape {
    private final Geometry geometry;
    private final double[] xs, ys, zs;

    private SculptureVoxelShape(Geometry geometry, double[] xs, double[] ys, double[] zs) {
        super(geometry.cells, xs, ys, zs);
        this.geometry = geometry;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
    }

    @Override
    public void forEachBox(VoxelShapes.BoxConsumer consumer) {
        emit(geometry.boxes, consumer);
    }

    int boxCount() {
        return geometry.boxes.length / 6;
    }

    @Override
    public void forEachEdge(VoxelShapes.BoxConsumer consumer) {
        emit(geometry.edges, consumer);
    }

    @Override
    public VoxelShape offset(double x, double y, double z) {
        if (x == 0 && y == 0 && z == 0) return this;
        return new SculptureVoxelShape(geometry, translate(xs, x), translate(ys, y), translate(zs, z));
    }

    private static double[] translate(double[] source, double distance) {
        if (distance == 0) return source;
        double[] moved = source.clone();
        for (int i = 0; i < moved.length; i++) moved[i] += distance;
        return moved;
    }

    private void emit(int[] indices, VoxelShapes.BoxConsumer consumer) {
        for (int i = 0; i < indices.length; i += 6) {
            consumer.consume(xs[indices[i]], ys[indices[i + 1]], zs[indices[i + 2]],
                    xs[indices[i + 3]], ys[indices[i + 4]], zs[indices[i + 5]]);
        }
    }

    static final class Geometry {
        private final BitSetVoxelSet cells;
        private final int[][] cuts = new int[3][];
        private final int[] boxes, edges;

        Geometry(BitSetVoxelSet source, int[] size) {
            // Keep every boundary of the fitted boxes. The other sampled planes do not subdivide the shape.
            IntArrayList sourceBoxes = new IntArrayList();
            source.forEachBox((x0, y0, z0, x1, y1, z1) -> append(sourceBoxes, x0, y0, z0, x1, y1, z1), true);
            int[][] mapped = new int[3][];
            for (int axis = 0; axis < 3; axis++) {
                BitSet boundaries = new BitSet(size[axis] + 1);
                for (int i = axis; i < sourceBoxes.size(); i += 3) boundaries.set(sourceBoxes.getInt(i));
                cuts[axis] = boundaries.stream().toArray();
                mapped[axis] = new int[size[axis] + 1];
                for (int i = 0; i < cuts[axis].length; i++) mapped[axis][cuts[axis][i]] = i;
            }
            cells = new BitSetVoxelSet(cuts[0].length - 1, cuts[1].length - 1, cuts[2].length - 1);
            for (int i = 0; i < sourceBoxes.size(); i += 6) {
                int x0 = mapped[0][sourceBoxes.getInt(i)], x1 = mapped[0][sourceBoxes.getInt(i + 3)];
                int y0 = mapped[1][sourceBoxes.getInt(i + 1)], y1 = mapped[1][sourceBoxes.getInt(i + 4)];
                int z0 = mapped[2][sourceBoxes.getInt(i + 2)], z1 = mapped[2][sourceBoxes.getInt(i + 5)];
                for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) {
                    cells.set(x, y, z);
                }
            }
            IntArrayList boxIndices = new IntArrayList(sourceBoxes.size());
            cells.forEachBox((x0, y0, z0, x1, y1, z1) -> append(boxIndices, x0, y0, z0, x1, y1, z1), true);
            boxes = boxIndices.toIntArray();
            IntArrayList edgeIndices = new IntArrayList();
            cells.forEachEdge((x0, y0, z0, x1, y1, z1) -> append(edgeIndices, x0, y0, z0, x1, y1, z1), true);
            edges = edgeIndices.toIntArray();
        }

        SculptureVoxelShape pose(double[] xs, double[] ys, double[] zs) {
            return new SculptureVoxelShape(this, coordinates(0, xs), coordinates(1, ys), coordinates(2, zs));
        }

        private double[] coordinates(int axis, double[] source) {
            return Arrays.stream(cuts[axis]).mapToDouble(i -> source[i]).toArray();
        }

        private static void append(IntArrayList target, int x0, int y0, int z0, int x1, int y1, int z1) {
            target.add(x0);
            target.add(y0);
            target.add(z0);
            target.add(x1);
            target.add(y1);
            target.add(z1);
        }
    }
}
