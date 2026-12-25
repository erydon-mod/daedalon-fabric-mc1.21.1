package com.oliver.daedalon.client.compat.packed;

import me.jellysquid.mods.sodium.client.gl.util.VertexRange;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;

import java.nio.ByteOrder;
import java.util.WeakHashMap;

/**
 * A certificate becomes visible only after the corresponding completed mesh has actually been
 * uploaded.
 */
public final class SectionTriangles {
    private static final int MINIMUM_QUADS = 128;
    private static final ThreadLocal<SectionTriangles> LOCAL =
            ThreadLocal.withInitial(SectionTriangles::new);
    private static final WeakHashMap<VertexRange[], int[]> UPLOADS = new WeakHashMap<>();
    private static boolean reported;
    private boolean building, hasModel;

    private SectionTriangles() {}

    public static void begin() {
        var state = LOCAL.get();
        state.building = true;
        state.hasModel = false;
    }

    public static void sawModel() {
        var state = LOCAL.get();
        if (state.building) state.hasModel = true;
    }

    public static void finish(ChunkBuildOutput result) {
        var state = LOCAL.get();
        state.building = false;
        if (!state.hasModel || result == null) return;
        var mesh = result.getMesh(DefaultTerrainRenderPasses.SOLID);
        if (mesh == null) return;
        VertexRange[] ranges = mesh.getVertexRanges();
        int vertices = 0;
        for (var r : ranges) {
            if (r == null) continue;
            if (r.vertexStart() < 0
                    || r.vertexCount() < 0
                    || (long) r.vertexStart() + r.vertexCount() > Integer.MAX_VALUE) return;
            vertices = Math.max(vertices, r.vertexStart() + r.vertexCount());
        }
        var bytes = mesh.getVertexData().getDirectBuffer().order(ByteOrder.nativeOrder());
        if (vertices == 0 || bytes.remaining() % vertices != 0 || bytes.position() != 0) return;
        int stride = bytes.remaining() / vertices;
        if (stride != 40 && stride != 20) return;
        int[] certified = null;
        for (int i = 0; i < ranges.length; i++) {
            var r = ranges[i];
            if (r == null
                    || r.vertexCount() < 4 * MINIMUM_QUADS
                    || !TriangleIndices.canKeepFirst(
                            bytes, stride, r.vertexStart(), r.vertexCount())) continue;
            if (certified == null) certified = new int[ranges.length];
            certified[i] = r.vertexCount() / 4;
        }
        if (certified != null)
            synchronized (UPLOADS) {
                UPLOADS.put(ranges, certified);
                if (TerrainProgram.DEBUG && !reported) {
                    reported = true;
                    org.slf4j.LoggerFactory.getLogger("Daedalon/PackedTerrain")
                            .info("Certified a completed Daedalon OBJ terrain mesh for upload");
                }
            }
    }

    public static int[] uploaded(VertexRange[] ranges) {
        synchronized (UPLOADS) {
            return UPLOADS.remove(ranges);
        }
    }
}
