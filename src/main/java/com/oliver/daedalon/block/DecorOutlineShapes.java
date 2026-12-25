package com.oliver.daedalon.block;

import net.minecraft.util.math.Box;
import net.minecraft.util.shape.BitSetVoxelSet;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.WeakHashMap;

/** Compact shapes for the client wireframe, cached by the actual shape of the selected piece. */
public final class DecorOutlineShapes {
    private static final int MAX_BOXES = 50;
    private static final int MAX_CELLS_PER_AXIS = 20;
    // Called on the render thread. Old fountain layouts and unloaded shapes can be collected.
    private static final Map<VoxelShape, VoxelShape> CACHE = new WeakHashMap<>();

    private DecorOutlineShapes() {}

    public static VoxelShape compact(VoxelShape source) {
        if (source.isEmpty() || source == VoxelShapes.fullCube()) return source;
        if (source instanceof SculptureVoxelShape fitted && fitted.boxCount() <= MAX_BOXES) return source;
        return CACHE.computeIfAbsent(source, DecorOutlineShapes::build);
    }

    private static VoxelShape build(VoxelShape source) {
        List<Box> boxes = source.getBoundingBoxes();
        if (boxes.size() <= MAX_BOXES) {
            Lattice exact = raster(boxes, new double[][]{boundaries(boxes, 0), boundaries(boxes, 1), boundaries(boxes, 2)});
            VoxelShape outline = exact.cappedShape();
            if (outline != null) return outline;
        }
        Box bounds = source.getBoundingBox();
        double longest = Math.max(bounds.maxX - bounds.minX,
                Math.max(bounds.maxY - bounds.minY, bounds.maxZ - bounds.minZ));
        for (int cells = MAX_CELLS_PER_AXIS; cells > 1; cells--) {
            double scale = cells / longest;
            Lattice candidate = raster(boxes, new double[][]{
                    uniform(bounds.minX, bounds.maxX, scale), uniform(bounds.minY, bounds.maxY, scale),
                    uniform(bounds.minZ, bounds.maxZ, scale)});
            VoxelShape outline = candidate.cappedShape();
            if (outline != null) return outline;
        }
        return VoxelShapes.cuboid(bounds);
    }

    private static double[] boundaries(List<Box> boxes, int axis) {
        var positions = new TreeSet<Double>();
        for (Box box : boxes) {
            positions.add(switch (axis) { case 0 -> box.minX; case 1 -> box.minY; default -> box.minZ; });
            positions.add(switch (axis) { case 0 -> box.maxX; case 1 -> box.maxY; default -> box.maxZ; });
        }
        return positions.stream().mapToDouble(Double::doubleValue).toArray();
    }

    private static double[] uniform(double min, double max, double scale) {
        int count = Math.max(1, (int) Math.ceil((max - min) * scale - 1e-9));
        double[] positions = new double[count + 1];
        for (int i = 0; i < count; i++) positions[i] = min + (max - min) * i / count;
        positions[count] = max;
        return positions;
    }

    private static Lattice raster(List<Box> boxes, double[][] positions) {
        int[] size = {positions[0].length - 1, positions[1].length - 1, positions[2].length - 1};
        var cells = new BitSetVoxelSet(size[0], size[1], size[2]);
        for (Box box : boxes) {
            int x0 = firstCell(positions[0], box.minX), x1 = endCell(positions[0], box.maxX);
            int y0 = firstCell(positions[1], box.minY), y1 = endCell(positions[1], box.maxY);
            int z0 = firstCell(positions[2], box.minZ), z1 = endCell(positions[2], box.maxZ);
            for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) {
                cells.set(x, y, z);
            }
        }
        return new Lattice(cells, size, positions);
    }

    private static int firstCell(double[] positions, double value) {
        int index = Arrays.binarySearch(positions, value);
        return index >= 0 ? index : Math.max(0, -index - 2);
    }

    private static int endCell(double[] positions, double value) {
        int index = Arrays.binarySearch(positions, value);
        return index >= 0 ? index : Math.min(positions.length - 1, -index - 1);
    }

    private record Lattice(BitSetVoxelSet cells, int[] size, double[][] positions) {
        VoxelShape cappedShape() {
            int[] count = {0};
            cells.forEachBox((x0, y0, z0, x1, y1, z1) -> count[0]++, true);
            if (count[0] > MAX_BOXES) return null;
            SculptureVoxelShape shape = new SculptureVoxelShape.Geometry(cells, size)
                    .pose(positions[0], positions[1], positions[2]);
            return shape.boxCount() <= MAX_BOXES ? shape : null;
        }
    }
}
