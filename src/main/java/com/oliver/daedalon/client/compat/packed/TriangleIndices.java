package com.oliver.daedalon.client.compat.packed;

import java.nio.ByteBuffer;

/** Sodium's stock quad consists of (0,1,2) and (2,3,0), with unchanged provoking vertices. */
public final class TriangleIndices {
    private TriangleIndices() {}

    public static boolean canKeepFirst(ByteBuffer data, int stride, int first, int vertices) {
        if (stride <= 0
                || first < 0
                || vertices <= 0
                || (vertices & 3) != 0
                || ((long) first + vertices) * stride > data.limit()) return false;
        int end = (first + vertices) * stride;
        for (int p = first * stride; p < end; p += 4 * stride) {
            int c = p + 2 * stride, d = p + 3 * stride;
            // Compare all packed attributes. Position equality alone is insufficient for a vertex
            // shader.
            if (!same(data, stride, c, d) && !same(data, stride, d, p) && !same(data, stride, p, c))
                return false;
        }
        return true;
    }

    private static boolean same(ByteBuffer data, int stride, int left, int right) {
        int i = 0;
        for (; i + 8 <= stride; i += 8)
            if (data.getLong(left + i) != data.getLong(right + i)) return false;
        for (; i < stride; i++) if (data.get(left + i) != data.get(right + i)) return false;
        return true;
    }

    public static boolean fitsExtendedBuffer(int quads) {
        return quads > 0 && quads <= Integer.MAX_VALUE / (9 * Integer.BYTES);
    }

    public static void append(ByteBuffer data, int quads) {
        var indices = data.asIntBuffer();
        int pos = 6 * quads;
        for (int q = 0; q < quads; q++) {
            int v = q * 4;
            indices.put(pos++, v);
            indices.put(pos++, v + 1);
            indices.put(pos++, v + 2);
        }
    }
}
