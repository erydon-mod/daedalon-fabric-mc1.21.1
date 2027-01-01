package com.oliver.daedalon.client.compat.packed;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;

import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;

class TriangleRunsTest {
    private static final int BASE = 400;
    private static final int QUADS = 4105;
    private static final long OFFSET = QUADS * 24L;

    private static boolean eligible(int q) {
        return (q >= 3 && q < 2051) || (q >= 2053 && q < 4103);
    }

    private static TriangleRuns mixed(int stride) {
        int first = 8;
        var data = ByteBuffer.allocate((first + QUADS * 4) * stride).order(ByteOrder.nativeOrder());
        // Same positions and UVs throughout. Differing packed attributes alone must retain both
        // triangles in the gaps. Alternate the three legal duplicate-corner patterns elsewhere.
        for (int q = 0; q < QUADS; q++) {
            int p = (first + q * 4 + 1) * stride - 1;
            data.put(p, (byte) 1);
            data.put(p + stride, (byte) 2);
            data.put(p + 2 * stride, (byte) (eligible(q) && q % 3 == 0 ? 1 : 3));
            data.put(p + 3 * stride, (byte) (eligible(q) ? q % 3 == 1 ? 3 : 1 : 4));
        }
        return TriangleRuns.inspect(data, stride, first, QUADS * 4);
    }

    @Test
    void requiresAnExactRunAtTheThresholdAndStillAcceptsWholeFaces() {
        for (int stride : new int[] {20, 24, 28, 32, 36, 40}) {
            var runs = mixed(stride);
            assertEquals(2, runs.size());
            assertEquals(3, runs.start(0));
            assertEquals(2051, runs.end(0));
            assertEquals(2053, runs.start(1));
            assertEquals(4103, runs.end(1));
            var data = ByteBuffer.allocate(2048 * 4 * stride);
            assertNotNull(TriangleRuns.inspect(data, stride, 0, 128 * 4));
            assertNull(TriangleRuns.inspect(data, stride, 0, 127 * 4));
            assertNull(TriangleRuns.inspect(data, stride, 0, 2048 * 4 + 4));
            assertNull(TriangleRuns.inspect(data, stride, -1, 2048 * 4));
            assertNull(TriangleRuns.inspect(data, stride, 0, 2048 * 4 - 1));
            assertNull(TriangleRuns.inspect(data, 16, 0, 2048 * 4));
            // Leave just 2047 eligible quads in a mixed face.
            data.put(2 * stride, (byte) 1);
            data.put(3 * stride, (byte) 2);
            assertNull(TriangleRuns.inspect(data, stride, 0, 2048 * 4));
        }
    }

    private static CertifiedSpans source(int base) {
        var spans = new CertifiedSpans();
        spans.reset(1);
        spans.record(0, base, QUADS * 6, mixed(40));
        spans.verifySlot(0, base, QUADS * 6, 0);
        spans.seal(1);
        return spans;
    }

    private static void put(MultiDrawBatch batch, int i, int base, int count, long ptr) {
        MemoryUtil.memPutInt(batch.pBaseVertex + 4L * i, base);
        MemoryUtil.memPutInt(batch.pElementCount + 4L * i, count);
        MemoryUtil.memPutAddress(batch.pElementPointer + (long) Pointer.POINTER_SIZE * i, ptr);
        batch.size = i + 1;
    }

    private static void check(MultiDrawBatch batch, int i, int base, int count, long ptr) {
        assertEquals(base, MemoryUtil.memGetInt(batch.pBaseVertex + 4L * i));
        assertEquals(count, MemoryUtil.memGetInt(batch.pElementCount + 4L * i));
        assertEquals(ptr, MemoryUtil.memGetAddress(batch.pElementPointer + (long) Pointer.POINTER_SIZE * i));
    }

    @Test
    void respectsBoundariesInAThousandOrderedAndClippedSubmissions() {
        var random = new Random(35174);
        var spans = source(BASE);
        var batch = new MultiDrawBatch(8);
        var planner = new TriangleBatch();
        try {
            for (int t = 0; t < 1000; t++) {
                int first = t == 0 ? 0 : random.nextInt(QUADS);
                int end = t == 0 ? QUADS : first + 1 + random.nextInt(QUADS - first);
                put(batch, 0, BASE + first * 4, (end - first) * 6, 0);
                var next = planner.compact(batch, t == 0, spans, OFFSET, t % 2 == 0);
                assertEquals(1, batch.size);
                check(batch, 0, BASE + first * 4, (end - first) * 6, 0);
                int i = 0;
                for (int q = first; q < end;) {
                    boolean compact = eligible(q);
                    int start = q++;
                    while (q < end && eligible(q) == compact) q++;
                    check(next, i++, BASE + start * 4, (q - start) * (compact ? 3 : 6), compact ? OFFSET : 0);
                }
                assertEquals(i, next.size);
            }
        } finally {
            batch.delete();
            planner.delete();
        }
    }

    @Test
    void actualIndexStreamRetainsAbsoluteOrderingAndTheShadowWriterVertex() {
        var spans = source(BASE);
        var batch = new MultiDrawBatch(8);
        var planner = new TriangleBatch();
        try {
            var bytes = ByteBuffer.allocate(QUADS * 9 * 4).order(ByteOrder.nativeOrder());
            var index = bytes.asIntBuffer();
            int[] stock = {0, 1, 2, 2, 3, 0};
            for (int q = 0; q < QUADS; q++) for (int corner : stock) index.put(q * 4 + corner);
            TriangleIndices.append(bytes, QUADS);
            put(batch, 0, BASE, QUADS * 6, 0);
            var result = planner.compact(batch, true, spans, OFFSET, true);
            int quad = 0;
            for (int i = 0; i < result.size; i++) {
                int base = MemoryUtil.memGetInt(result.pBaseVertex + 4L * i);
                int count = MemoryUtil.memGetInt(result.pElementCount + 4L * i);
                long pointer = MemoryUtil.memGetAddress(result.pElementPointer + (long) Pointer.POINTER_SIZE * i);
                int element = Math.toIntExact(pointer / Integer.BYTES);
                int end = element + count;
                while (element < end) {
                    int retained = eligible(quad) ? 3 : 6;
                    for (int c = 0; c < retained; c++) {
                        int vertex = base + index.get(element++);
                        assertEquals(BASE + 4 * quad + stock[c], vertex);
                        if (c == 0) assertEquals(0, vertex & 3);
                    }
                    quad++;
                }
                assertEquals(end, element);
            }
            assertEquals(QUADS, quad);
        } finally {
            batch.delete();
            planner.delete();
        }
    }

    @Test
    void rollsBackAWholeSlotWhenFullAndPreservesUnrelatedCommands() {
        var spans = source(BASE);
        var batch = new MultiDrawBatch(8);
        var planner = new TriangleBatch();
        try {
            put(batch, 0, BASE + 20, 60, 0);
            put(batch, 1, BASE, QUADS * 6, 0);
            put(batch, 2, 67000, 222, 504);
            put(batch, 3, 70100, 6, 0);
            put(batch, 4, 90100, 6, 0);
            var next = planner.compact(batch, false, spans, OFFSET, true);
            assertNotSame(batch, next);
            assertEquals(5, next.size);
            check(next, 0, BASE + 20, 30, OFFSET);
            check(next, 1, BASE, QUADS * 6, 0);
            check(next, 2, 67000, 222, 504);
            check(next, 3, 70100, 6, 0);
            check(next, 4, 90100, 6, 0);
            check(batch, 0, BASE + 20, 60, 0);
            check(batch, 1, BASE, QUADS * 6, 0);
            check(batch, 2, 67000, 222, 504);
        } finally {
            batch.delete();
            planner.delete();
        }
    }

    @Test
    void rejectsUnverifiedAndUnsafeInputs() {
        var spans = source(BASE);
        var batch = new MultiDrawBatch(8);
        var planner = new TriangleBatch();
        try {
            put(batch, 0, BASE, QUADS * 6, 0);
            assertSame(batch, planner.compact(batch, true, spans, OFFSET - 24, true));
            assertSame(batch, planner.compact(batch, true, spans, OFFSET + 8, true));
            assertSame(batch, planner.compact(batch, true, spans, 0, false));
            put(batch, 0, BASE, QUADS * 6, 4);
            assertSame(batch, planner.compact(batch, true, spans, OFFSET, false));
            put(batch, 0, BASE + 1, QUADS * 6, 0);
            assertSame(batch, planner.compact(batch, true, source(BASE + 1), OFFSET, true));
            assertSame(batch, planner.compact(batch, true, spans, OFFSET, false));
            put(batch, 0, BASE + 5, 60, 0);
            assertSame(batch, planner.compact(batch, false, spans, OFFSET, false));
            put(batch, 0, BASE, QUADS * 6, 0);
            spans.reset(2);
            spans.record(0, BASE, QUADS * 6, mixed(20));
            spans.record(1, BASE + 20, 60, null);
            spans.seal(2);
            assertSame(batch, planner.compact(batch, false, spans, OFFSET, true));
            spans.reset(1);
            spans.record(0, BASE, QUADS * 6 - 6, mixed(20));
            spans.seal(1);
            put(batch, 0, BASE, QUADS * 6 - 6, 0);
            assertSame(batch, planner.compact(batch, true, spans, OFFSET, true));
        } finally {
            batch.delete();
            planner.delete();
        }
    }
}
