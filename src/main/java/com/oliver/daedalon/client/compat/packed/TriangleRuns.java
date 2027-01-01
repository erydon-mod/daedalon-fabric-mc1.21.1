package com.oliver.daedalon.client.compat.packed;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Exact duplicate-corner intervals within one completed Sodium face, in original quad order. */
public final class TriangleRuns {
    private static final int MIN_WHOLE = 128;
    private static final int MIN_RUN = 2048;
    final int quads;
    private final int[] intervals;

    private TriangleRuns(int quads, int[] intervals) {
        this.quads = quads;
        this.intervals = intervals;
    }

    static TriangleRuns inspect(ByteBuffer data, int stride, int first, int vertices) {
        if ((stride < 20 || stride > 40 || (stride & 3) != 0)
                || first < 0
                || vertices < MIN_WHOLE * 4
                || (vertices & 3) != 0
                || ((long) first + vertices) * stride > data.limit()) return null;
        int quads = vertices / 4;
        int[] runs = null;
        int length = 0, start = 0;
        for (int q = 0; q <= quads; q++) {
            if (q < quads && TriangleIndices.canKeepFirst(data, stride, first + q * 4, 4)) continue;
            if (q == quads && start == 0) return new TriangleRuns(quads, null);
            if (q - start >= MIN_RUN) {
                if (runs == null) runs = new int[8];
                else if (length == runs.length) runs = Arrays.copyOf(runs, length * 2);
                runs[length++] = start;
                runs[length++] = q;
            }
            if (length == 0 && quads - q - 1 < MIN_RUN) return null;
            start = q + 1;
        }
        return runs == null ? null : new TriangleRuns(quads, Arrays.copyOf(runs, length));
    }

    int size() {
        return intervals == null ? 1 : intervals.length / 2;
    }

    int start(int i) {
        return intervals == null ? 0 : intervals[2 * i];
    }

    int end(int i) {
        return intervals == null ? quads : intervals[2 * i + 1];
    }
}
