package com.oliver.daedalon.benchmark.gpu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.GL15;

/** Nonblocking GPU timestamps on precisely the frames selected by the shipped recorder. */
public final class DetailedGpuTimings {
    private static final int SLOTS = 4;
    private static final int MAX_SPANS = 96;
    private static final int QUERIES_PER_SLOT = 2 + 2 * MAX_SPANS;
    private static final Map<Integer, String> programNames = new java.util.HashMap<>();
    private static DetailedGpuTimings active;

    private final int[] queries = new int[SLOTS * QUERIES_PER_SLOT];
    private final Sample[] slots = new Sample[SLOTS];
    private final List<Map<String, Object>> samples = new ArrayList<>();
    private Sample recording;
    private boolean allocated;
    private int received, drops, invalid, pendingAtFinish;
    private String failure;

    public static void registerProgram(int id, String name) { programNames.put(id, name); }
    public static String program(int id) { return programNames.getOrDefault(id, "unknown-" + id); }
    public static boolean sampling() { return active != null && active.recording != null; }

    public void open() {
        if (failure != null) return;
        try {
            if (!allocated) {
                GL15.glGenQueries(queries);
                allocated = true;
            }
            drain();
            received++;
            for (int i = 0; i < SLOTS; i++) {
                if (slots[i] != null) continue;
                recording = slots[i] = new Sample(received, i * QUERIES_PER_SLOT);
                stamp(recording.base);
                active = this;
                return;
            }
            drops++;
        } catch (RuntimeException | LinkageError ex) { disable(ex); }
    }

    public static void start(String name) {
        if (!sampling()) return;
        try {
            var s = active.recording;
            if (s.invalid) return;
            if (s.count == MAX_SPANS) { s.invalid = true; return; }
            int span = s.count++;
            s.names[span] = name;
            s.stack[s.depth++] = span;
            active.stamp(s.base + 2 + 2 * span);
        } catch (RuntimeException | LinkageError ex) { active.disable(ex); }
    }

    public static void end() {
        if (!sampling()) return;
        try {
            var s = active.recording;
            if (s.invalid) return;
            if (s.depth == 0) { s.invalid = true; return; }
            int span = s.stack[--s.depth];
            active.stamp(s.base + 3 + 2 * span);
        } catch (RuntimeException | LinkageError ex) { active.disable(ex); }
    }

    public void close() {
        if (failure != null) return;
        try {
            if (recording != null) {
                recording.invalid |= recording.depth != 0 || recording.count == 0;
                stamp(recording.base + 1);
                recording = null;
                active = null;
            }
            drain();
        } catch (RuntimeException | LinkageError ex) { disable(ex); }
    }

    public Map<String, Object> finish() {
        close();
        for (var s : slots) if (s != null) pendingAtFinish++;
        if (allocated) {
            try { GL15.glDeleteQueries(queries); }
            catch (RuntimeException | LinkageError ex) { disable(ex); }
        }
        return Map.of("schema", 1, "support", failure == null ? "OK" : failure, "samples", List.copyOf(samples),
                "requestedSamples", received, "ringDrops", drops, "invalidSamples", invalid,
                "unresolvedAtFinish", pendingAtFinish,
                "timing", "GPU command-timeline nanoseconds. Nested scopes overlap. setup outside program draws is separate.");
    }

    private void disable(Throwable cause) {
        failure = cause.toString();
        recording = null;
        if (active == this) active = null;
    }

    private void drain() {
        for (int slot = 0; slot < SLOTS; slot++) {
            var s = slots[slot];
            if (s == null || s == recording || !available(s.base + 1)) continue;
            if (s.invalid) { invalid++; slots[slot] = null; continue; }
            boolean ready = available(s.base);
            for (int i = 0; ready && i < s.count; i++) {
                ready = available(s.base + 2 + 2 * i) && available(s.base + 3 + 2 * i);
            }
            if (!ready) continue;
            var totals = new LinkedHashMap<String, Long>();
            var spans = new ArrayList<Map<String, Object>>(s.count);
            long start = read(s.base), end = read(s.base + 1);
            boolean valid = end >= start;
            for (int i = 0; valid && i < s.count; i++) {
                long begin = read(s.base + 2 + 2 * i), finish = read(s.base + 3 + 2 * i);
                valid = begin >= start && finish >= begin && finish <= end;
                totals.merge(s.names[i], finish - begin, Long::sum);
                spans.add(Map.of("stage", s.names[i], "beginNanos", begin - start, "elapsedNanos", finish - begin));
            }
            if (valid) samples.add(Map.of("sample", s.serial, "frameTimelineNanos", end - start,
                    "stageNanos", totals, "spans", spans));
            else invalid++;
            slots[slot] = null;
        }
    }

    private void stamp(int i) { ARBTimerQuery.glQueryCounter(queries[i], ARBTimerQuery.GL_TIMESTAMP); }
    private boolean available(int i) { return GL15.glGetQueryObjecti(queries[i], GL15.GL_QUERY_RESULT_AVAILABLE) != 0; }
    private long read(int i) { return ARBTimerQuery.glGetQueryObjectui64(queries[i], GL15.GL_QUERY_RESULT); }

    private static final class Sample {
        final int serial, base;
        final String[] names = new String[MAX_SPANS];
        final int[] stack = new int[MAX_SPANS];
        int count, depth;
        boolean invalid;
        Sample(int serial, int base) { this.serial = serial; this.base = base; }
    }
}
