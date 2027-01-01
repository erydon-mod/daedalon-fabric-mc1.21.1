package com.oliver.daedalon.client.compat.packed;

import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;

/** A render-thread scratch batch. No caller-owned command, vertex or index data is modified. */
final class TriangleBatch {
    private static final int MAX_COMMANDS = 4096;
    private MultiDrawBatch output;

    void delete() {
        if (output != null) output.delete();
        output = null;
    }

    MultiDrawBatch compact(
            MultiDrawBatch batch, boolean original, CertifiedSpans spans, long offset, boolean shadow) {
        int capacity = Math.min(batch.capacity(), MAX_COMMANDS);
        if (batch.size <= 0 || batch.size > capacity || offset <= 0 || offset % 24 != 0) return batch;
        if (output == null || output.capacity() < capacity) {
            delete();
            output = new MultiDrawBatch(capacity);
        }
        output.clear();
        boolean changed = false;
        for (int i = 0; i < batch.size; i++) {
            int base = MemoryUtil.memGetInt(batch.pBaseVertex + 4L * i);
            int count = MemoryUtil.memGetInt(batch.pElementCount + 4L * i);
            long pointer = MemoryUtil.memGetAddress(batch.pElementPointer + (long) Pointer.POINTER_SIZE * i);
            int slot = spans.resolve(i, original, base, count, pointer);
            int quads = count / 6;
            // Reserve one stock command for every remaining slot. If a split would overflow,
            // roll back the entire slot. Never issue a truncated interval.
            int limit = capacity - (batch.size - i - 1);
            int mark = output.size;
            if (slot >= 0
                    && (!shadow || (base & 3) == 0)
                    && quads <= offset / (6 * Integer.BYTES)
                    && base + 4L * quads <= Integer.MAX_VALUE
                    && split(spans.runs(slot), spans.base(slot), (base - spans.base(slot)) / 4,
                            quads, limit, offset)) {
                changed = true;
            } else {
                output.size = mark;
                add(base, count, pointer);
            }
        }
        return changed ? output : batch;
    }

    // The material renderer may have selected a strict subset of the certified face. Intersect
    // before writing anything. Moving the base by four per quad preserves absolute gl_VertexID.
    private boolean split(
            TriangleRuns runs, int base, int first, int length, int limit, long offset) {
        int cursor = first, end = first + length;
        for (int i = 0; i < runs.size(); i++) {
            int from = Math.max(first, runs.start(i));
            int to = Math.min(end, runs.end(i));
            if (from >= end) break;
            if (from >= to) continue;
            int needed = 1 + (cursor < from ? 1 : 0) + (to < end ? 1 : 0);
            if (output.size + needed > limit) return false;
            if (cursor < from) add(base + 4 * cursor, 6 * (from - cursor), 0);
            add(base + 4 * from, 3 * (to - from), offset);
            cursor = to;
        }
        if (cursor == first) return false;
        if (cursor < end) add(base + 4 * cursor, 6 * (end - cursor), 0);
        return true;
    }

    private void add(int base, int count, long pointer) {
        int i = output.size++;
        MemoryUtil.memPutInt(output.pBaseVertex + 4L * i, base);
        MemoryUtil.memPutInt(output.pElementCount + 4L * i, count);
        MemoryUtil.memPutAddress(output.pElementPointer + (long) Pointer.POINTER_SIZE * i, pointer);
    }
}
