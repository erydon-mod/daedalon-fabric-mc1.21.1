import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/** Fits a small set of disjoint boxes around the occupied cells of a sculpture. */
final class SculptureCollision {
    private SculptureCollision() {}

    static BitSet compact(int[] size, List<BitSet> partitions, BitSet protectedAir, BitSet overhang,
                          int budget, Predicate<BitSet> preserves) {
        var air = protectedAir.isEmpty() ? null : new Volume(size, protectedAir);
        var whole = new Box(new int[3], size.clone());
        var leaves = new ArrayList<Box>();
        var splits = new PriorityQueue<>(Comparator.comparingLong(Split::gain).reversed());
        for (BitSet partition : partitions) {
            var source = new Volume(size, partition);
            Box leaf = source.tighten(whole);
            leaves.add(leaf);
            offerSplit(splits, leaf, source, air);
        }

        var candidates = new ArrayList<List<Box>>();
        candidates.add(List.copyOf(leaves));
        while (!splits.isEmpty() && leaves.size() < budget) {
            Split next = splits.remove();
            leaves.remove(next.parent());
            leaves.add(next.first());
            leaves.add(next.second());
            candidates.add(List.copyOf(leaves));
            offerSplit(splits, next.first(), next.source(), air);
            offerSplit(splits, next.second(), next.source(), air);
        }

        // Splits only take away empty space. Start with the tightest cover and check Minecraft's own
        // merging order in all facings, since it can decompose the union differently than the fit.
        for (int i = candidates.size() - 1; i >= 0; i--) {
            BitSet candidate = new BitSet(size[0] * size[1] * size[2]);
            for (Box leaf : candidates.get(i)) leaf.paint(candidate, size);
            // A box corner can exceed the diagonal envelope even after the best split.
            // Trim only empty cells, then check the actual merged box count in every rotation.
            candidate.andNot(overhang);
            if (preserves.test(candidate) && DecorCollisionCompiler.withinBoxBudget(size, candidate, budget)) {
                return candidate;
            }
        }
        return null;
    }

    private static void offerSplit(PriorityQueue<Split> splits, Box parent, Volume source, Volume air) {
        long parentCost = cost(parent, air);
        Split best = null;
        for (int axis = 0; axis < 3; axis++) {
            for (int cut = parent.low[axis] + 1; cut < parent.high[axis]; cut++) {
                Box first = source.tighten(parent.through(axis, cut));
                Box second = source.tighten(parent.from(axis, cut));
                long gain = parentCost - cost(first, air) - cost(second, air);
                if (gain > 0 && (best == null || gain > best.gain())) {
                    best = new Split(parent, first, second, source, gain);
                }
            }
        }
        if (best != null) splits.add(best);
    }

    private static long cost(Box box, Volume air) {
        return box.volume() + (air == null ? 0 : (long) air.count(box) * air.cells);
    }

    private record Split(Box parent, Box first, Box second, Volume source, long gain) {}

    private record Box(int[] low, int[] high) {
        Box through(int axis, int cut) {
            int[] end = high.clone();
            end[axis] = cut;
            return new Box(low, end);
        }

        Box from(int axis, int cut) {
            int[] start = low.clone();
            start[axis] = cut;
            return new Box(start, high);
        }

        int volume() {
            return (high[0] - low[0]) * (high[1] - low[1]) * (high[2] - low[2]);
        }

        void paint(BitSet cells, int[] size) {
            for (int x = low[0]; x < high[0]; x++) for (int y = low[1]; y < high[1]; y++) {
                int row = (x * size[1] + y) * size[2];
                cells.set(row + low[2], row + high[2]);
            }
        }
    }

    /** Summed voxel counts for comparing many possible splits without walking their interiors. */
    private static final class Volume {
        private final int[] sums;
        private final int widthY, widthZ, cells;

        private Volume(int[] size, BitSet occupied) {
            widthY = size[1] + 1;
            widthZ = size[2] + 1;
            cells = size[0] * size[1] * size[2];
            sums = new int[(size[0] + 1) * widthY * widthZ];
            for (int x = 1; x <= size[0]; x++) for (int y = 1; y <= size[1]; y++) {
                int row = ((x - 1) * size[1] + y - 1) * size[2];
                for (int z = 1; z <= size[2]; z++) {
                    sums[index(x, y, z)] = (occupied.get(row + z - 1) ? 1 : 0)
                            + at(x - 1, y, z) + at(x, y - 1, z) + at(x, y, z - 1)
                            - at(x - 1, y - 1, z) - at(x - 1, y, z - 1) - at(x, y - 1, z - 1)
                            + at(x - 1, y - 1, z - 1);
                }
            }
        }

        private int index(int x, int y, int z) { return (x * widthY + y) * widthZ + z; }
        private int at(int x, int y, int z) { return sums[index(x, y, z)]; }

        private int count(Box box) {
            int x0 = box.low[0], y0 = box.low[1], z0 = box.low[2];
            int x1 = box.high[0], y1 = box.high[1], z1 = box.high[2];
            return at(x1, y1, z1) - at(x0, y1, z1) - at(x1, y0, z1) - at(x1, y1, z0)
                    + at(x0, y0, z1) + at(x0, y1, z0) + at(x1, y0, z0) - at(x0, y0, z0);
        }

        private Box tighten(Box box) {
            Box tight = new Box(box.low.clone(), box.high.clone());
            int total = count(tight);
            for (int axis = 0; axis < 3; axis++) {
                while (true) {
                    tight.low[axis]++;
                    if (count(tight) != total) {
                        tight.low[axis]--;
                        break;
                    }
                }
                while (true) {
                    tight.high[axis]--;
                    if (count(tight) != total) {
                        tight.high[axis]++;
                        break;
                    }
                }
            }
            return tight;
        }
    }
}
