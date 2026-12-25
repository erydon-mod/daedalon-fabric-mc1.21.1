package com.oliver.daedalon.client.compat.packed;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;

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
    private static final WeakHashMap<int[], int[]> UPLOADS = new WeakHashMap<>();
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
        int[] counts = mesh.getVertexCounts();
        int vertices = 0;
        for (int count : counts) {
            if (count < 0 || (count & 3) != 0 || (long) vertices + count > Integer.MAX_VALUE) return;
            vertices += count;
        }
        var bytes = mesh.getVertexData().getDirectBuffer().order(ByteOrder.nativeOrder());
        if (vertices == 0 || bytes.remaining() % vertices != 0 || bytes.position() != 0) return;
        int stride = bytes.remaining() / vertices;
        if (stride < 20 || stride > 36 || (stride & 3) != 0) return;
        int[] certified = null;
        int first = 0;
        // Sodium 0.6 packs facing slices consecutively and passes the same counts to storage.
        for (int i = 0; i < counts.length; i++) {
            int count = counts[i];
            if (count >= 4 * MINIMUM_QUADS && TriangleIndices.canKeepFirst(bytes, stride, first, count)) {
                if (certified == null) certified = new int[counts.length];
                certified[i] = count / 4;
            }
            first += count;
        }
        if (certified != null)
            synchronized (UPLOADS) {
                UPLOADS.put(counts, certified);
                if (TerrainProgram.DEBUG && !reported) {
                    reported = true;
                    org.slf4j.LoggerFactory.getLogger("Daedalon/PackedTerrain")
                            .info("Certified a completed Daedalon OBJ terrain mesh for upload");
                }
            }
    }

    public static int[] uploaded(int[] counts) {
        synchronized (UPLOADS) {
            return UPLOADS.remove(counts);
        }
    }
}
