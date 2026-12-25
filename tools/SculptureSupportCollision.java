import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.function.Predicate;

/** Keeps the open space between animal supports during collision box partitioning. */
final class SculptureSupportCollision {
    private static final double[] STANDING_SUPPORTS = {.01, .75, 1.05};
    private static final double[] REARING_SUPPORTS = {.01, .18};
    // Side-on rays through the underbelly or below the raised forelegs, in fitted source metres.
    private static final double[][] STANDING_OPENINGS = {{.65, -.02}, {.8, 0}};
    private static final double[][] REARING_OPENINGS = {{.45, .9}, {.8, .95}, {1.15, .75}};
    // The approved gallery's lean/limit models use a different figure height from the source assets.
    private static final double[] LION_STATANT_SUPPORT_FRACTIONS = {.03};
    private static final double LION_STATANT_SUPPORT_PARTITION_FRACTION = .09;
    private static final double[] LION_COUCHANT_SUPPORT_FRACTIONS = {.03};
    private static final double[][] NO_FIXED_OPENINGS = new double[0][];

    private SculptureSupportCollision() {}

    static boolean appliesTo(String name) {
        return switch (name) {
            case "horse_standing_statue", "horse_rearing_statue", "lion_statant_statue", "lion_couchant_statue" -> true;
            default -> false;
        };
    }

    static List<BitSet> partitions(String name, int[] size, BitSet solid, double[][] limits) {
        int[] layers = supportLayers(name, size, limits);
        int lastSupportLayer = name.equals("lion_statant_statue")
                ? (int) (size[1] * LION_STATANT_SUPPORT_PARTITION_FRACTION) : layers[layers.length - 1];
        int strideX = size[1] * size[2], strideY = size[2];
        var remaining = new BitSet();
        for (int cell = solid.nextSetBit(0); cell >= 0; cell = solid.nextSetBit(cell + 1)) {
            if (cell / strideY % size[1] <= lastSupportLayer) remaining.set(cell);
        }
        var upper = (BitSet) solid.clone();
        upper.andNot(remaining);
        var parts = new ArrayList<BitSet>();
        parts.add(upper);
        var frontier = new ArrayDeque<Integer>();
        for (int seed = remaining.nextSetBit(0); seed >= 0; seed = remaining.nextSetBit(0)) {
            var support = new BitSet();
            take(seed, remaining, frontier);
            while (!frontier.isEmpty()) {
                int cell = frontier.removeFirst();
                int x = cell / strideX, y = cell / strideY % size[1], z = cell % size[2];
                support.set(cell);
                if (x > 0) take(cell - strideX, remaining, frontier);
                if (x + 1 < size[0]) take(cell + strideX, remaining, frontier);
                if (y > 0) take(cell - strideY, remaining, frontier);
                if (y < lastSupportLayer) take(cell + strideY, remaining, frontier);
                if (z > 0) take(cell - 1, remaining, frontier);
                if (z + 1 < size[2]) take(cell + 1, remaining, frontier);
            }
            parts.add(support);
        }
        return parts;
    }

    private static void take(int cell, BitSet remaining, ArrayDeque<Integer> frontier) {
        if (remaining.get(cell)) {
            remaining.clear(cell);
            frontier.addLast(cell);
        }
    }

    static BitSet protectedSpace(String name, int angle, int[] size, BitSet solid, double[][] limits) {
        var result = new BitSet();
        for (int layer : supportLayers(name, size, limits)) {
            var slice = new Slice(size, solid, layer);
            slice.labelSupports();
            slice.protectBoundaries(result);
        }
        for (double[] point : openings(name)) {
            result.or(sideRay(angle, size, limits, point[0], point[1]));
        }
        if (result.intersects(solid)) {
            throw new IllegalArgumentException("Sculpture source collision has closed a protected opening: " + name + "/" + angle);
        }
        return result;
    }

    static Predicate<BitSet> validator(String name, int angle, int[] size, BitSet source, double[][] limits) {
        int[] layers = supportLayers(name, size, limits);
        int[] expected = switch (name) {
            case "horse_standing_statue" -> Arrays.stream(layers).map(layer -> 4).toArray();
            case "horse_rearing_statue" -> Arrays.stream(layers).map(layer -> 3).toArray();
            default -> Arrays.stream(layers).map(layer -> new Slice(size, source, layer).labelSupports()).toArray();
        };
        var fixedAir = new BitSet();
        for (double[] point : openings(name)) {
            fixedAir.or(sideRay(angle, size, limits, point[0], point[1]));
        }
        return candidate -> {
            if (candidate.intersects(fixedAir)) return false;
            for (int i = 0; i < layers.length; i++) {
                if (new Slice(size, candidate, layers[i]).labelSupports() != expected[i]) return false;
            }
            return true;
        };
    }

    private static int[] supportLayers(String name, int[] size, double[][] limits) {
        return switch (name) {
            case "horse_standing_statue" -> Arrays.stream(STANDING_SUPPORTS)
                    .mapToInt(height -> heightIndex(height, size, limits)).toArray();
            case "horse_rearing_statue" -> Arrays.stream(REARING_SUPPORTS)
                    .mapToInt(height -> heightIndex(height, size, limits)).toArray();
            case "lion_statant_statue" -> Arrays.stream(LION_STATANT_SUPPORT_FRACTIONS)
                    .mapToInt(fraction -> (int) (size[1] * fraction)).distinct().toArray();
            case "lion_couchant_statue" -> Arrays.stream(LION_COUCHANT_SUPPORT_FRACTIONS)
                    .mapToInt(fraction -> (int) (size[1] * fraction)).distinct().toArray();
            default -> throw new IllegalArgumentException("No sculpture support data for " + name);
        };
    }

    private static double[][] openings(String name) {
        return switch (name) {
            case "horse_standing_statue" -> STANDING_OPENINGS;
            case "horse_rearing_statue" -> REARING_OPENINGS;
            default -> NO_FIXED_OPENINGS;
        };
    }

    private static int heightIndex(double height, int[] size, double[][] limits) {
        return (int) ((height - limits[0][1]) * size[1] / (limits[1][1] - limits[0][1]));
    }

    private static BitSet sideRay(int angle, int[] size, double[][] limits, double height, double sourceZ) {
        double sin = angle == 0 ? 0 : Math.sqrt(.5);
        double cos = angle == 0 ? 1 : sin;
        double stepX = (limits[1][0] - limits[0][0]) / size[0];
        double stepZ = (limits[1][2] - limits[0][2]) / size[2];
        int y = heightIndex(height, size, limits);
        var ray = new BitSet();
        for (int x = 0; x < size[0]; x++) for (int z = 0; z < size[2]; z++) {
            double loX = limits[0][0] + x * stepX;
            double loZ = limits[0][2] + z * stepZ;
            // The inverse-rotated cell's source Z interval crosses the side-on ray.
            double min = loZ * cos - (loX + stepX) * sin;
            double max = (loZ + stepZ) * cos - loX * sin;
            if (sourceZ > min + 1e-7 && sourceZ < max - 1e-7) {
                ray.set((x * size[1] + y) * size[2] + z);
            }
        }
        return ray;
    }

    private static final class Slice {
        private final int nx, ny, nz, y;
        private final BitSet solid;
        private final int[] labels;
        private final ArrayDeque<Integer> frontier = new ArrayDeque<>();

        Slice(int[] size, BitSet solid, int y) {
            nx = size[0];
            ny = size[1];
            nz = size[2];
            this.y = y;
            this.solid = solid;
            labels = new int[nx * nz];
        }

        int labelSupports() {
            int components = 0;
            for (int cell = 0; cell < labels.length; cell++) {
                if (labels[cell] == 0 && solid.get(index(cell))) {
                    label(cell, ++components, true);
                    flood(true);
                }
            }
            return components;
        }

        void protectBoundaries(BitSet result) {
            // Grow the labels outwards, then reserve the empty cells on both sides of each
            // boundary so fitting a bounding box cannot join two separate supports.
            for (int i = 0; i < labels.length; i++) if (labels[i] != 0) frontier.addLast(i);
            flood(false);
            for (int cell = 0; cell < labels.length; cell++) {
                if (cell / nz + 1 < nx) protectEdge(cell, cell + nz, result);
                if (cell % nz + 1 < nz) protectEdge(cell, cell + 1, result);
            }
        }

        private void flood(boolean occupiedOnly) {
            while (!frontier.isEmpty()) {
                int cell = frontier.removeFirst();
                int x = cell / nz, z = cell % nz;
                int label = labels[cell];
                if (x > 0) label(cell - nz, label, occupiedOnly);
                if (x + 1 < nx) label(cell + nz, label, occupiedOnly);
                if (z > 0) label(cell - 1, label, occupiedOnly);
                if (z + 1 < nz) label(cell + 1, label, occupiedOnly);
            }
        }

        private void label(int cell, int label, boolean occupiedOnly) {
            if (labels[cell] == 0 && (!occupiedOnly || solid.get(index(cell)))) {
                labels[cell] = label;
                frontier.addLast(cell);
            }
        }

        private void protectEdge(int a, int b, BitSet result) {
            if (labels[a] != labels[b]) {
                if (!solid.get(index(a))) result.set(index(a));
                if (!solid.get(index(b))) result.set(index(b));
            }
        }

        private int index(int cell) {
            return (cell / nz * ny + y) * nz + cell % nz;
        }
    }
}
