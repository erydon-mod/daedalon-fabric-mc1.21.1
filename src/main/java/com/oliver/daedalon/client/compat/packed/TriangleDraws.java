package com.oliver.daedalon.client.compat.packed;

import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlTessellation;
import net.caffeinemc.mods.sodium.client.render.chunk.SharedQuadIndexBuffer;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataUnsafe;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;

import net.irisshaders.iris.api.v0.IrisApi;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;
import org.slf4j.LoggerFactory;

/** Render-thread state for one synchronous Sodium region submission. */
public final class TriangleDraws {
    private static final CertifiedSpans RANGES = new CertifiedSpans();
    private static SharedQuadIndexBuffer indices;
    private static RenderRegion region;
    private static TriangleStorage storage;
    private static final TriangleBatch COMPACT = new TriangleBatch();
    private static MultiDrawBatch source;
    private static boolean submitting;
    private static GlTessellation tessellation;
    private static TriangleRuns[] selected;
    private static boolean solid, shadow, requested;
    private static boolean mainReported, shadowReported, mixedMainReported, mixedShadowReported;

    private TriangleDraws() {}

    public static void begin(SharedQuadIndexBuffer buffer, TerrainRenderPass pass) {
        clear();
        solid =
                pass == DefaultTerrainRenderPasses.SOLID
                        && buffer.getIndexType() == SharedQuadIndexBuffer.IndexType.INTEGER;
        if (solid) {
            shadow = IrisApi.getInstance().isRenderingShadowPass();
            indices = buffer;
        }
    }

    public static void clear() {
        solid = false;
        shadow = false;
        requested = false;
        indices = null;
        region = null;
        selected = null;
        storage = null;
        source = null;
        tessellation = null;
    }

    public static boolean requested() {
        return requested;
    }

    public static boolean selecting(TriangleStorage candidate) {
        return storage != null && storage == candidate;
    }

    public static void select(TriangleRuns[] faces) {
        selected = faces;
    }

    public static void regionStart(
            MultiDrawBatch batch, RenderRegion next, TriangleStorage candidate) {
        requested = false;
        selected = null;
        storage = null;
        source = null;
        tessellation = null;
        region = null;
        if (!solid || !candidate.daedalon$hasTriangles() || !TerrainProgram.permits(shadow)) return;
        storage = candidate;
        source = batch;
        region = next;
        RANGES.reset(batch.capacity());
    }

    public static void record(MultiDrawBatch batch, long section, int mask) {
        if (source != batch) return;
        int slot = batch.size;
        for (int i = 0; i < 7; i++) {
            if ((mask & 1 << i) == 0) continue;
            int count = (int) SectionRenderDataUnsafe.getElementCount(section, i);
            TriangleRuns certified = selected != null && i < selected.length ? selected[i] : null;
            RANGES.record(
                    slot++,
                    (int) SectionRenderDataUnsafe.getVertexOffset(section, i),
                    count,
                    certified);
            if (certified != null && 6L * certified.quads == count) requested = true;
        }
        selected = null;
    }

    public static void seal(MultiDrawBatch batch) {
        if (source != batch || !requested) return;
        for (int i = 0; i < batch.size; i++) {
            RANGES.verifySlot(
                    i,
                    MemoryUtil.memGetInt(batch.pBaseVertex + 4L * i),
                    MemoryUtil.memGetInt(batch.pElementCount + 4L * i),
                    MemoryUtil.memGetAddress(
                            batch.pElementPointer + (long) Pointer.POINTER_SIZE * i));
        }
        RANGES.seal(batch.size);
    }

    public static void tessellation(RenderRegion prepared, GlTessellation value) {
        if (requested && region == prepared) tessellation = value;
    }

    public static MultiDrawBatch compact(GlTessellation actual, MultiDrawBatch batch) {
        if (!requested || submitting || tessellation != actual || !TerrainProgram.permits(shadow))
            return batch;
        long offset = ((CompactIndexBuffer) indices).daedalon$triangleOffset();
        var result = COMPACT.compact(batch, batch == source, RANGES, offset, shadow);
        submitting = result != batch;
        return result;
    }

    public static void submitted(boolean mixed) {
        if (mixed && !(shadow ? mixedShadowReported : mixedMainReported)) {
            if (shadow) mixedShadowReported = true;
            else mixedMainReported = true;
            LoggerFactory.getLogger("Daedalon/PackedTerrain")
                    .info("Compact terrain subranges active in the {} solid pass", shadow ? "shadow" : "main");
        }
        if (shadow ? shadowReported : mainReported) return;
        if (shadow) shadowReported = true;
        else mainReported = true;
        LoggerFactory.getLogger("Daedalon/PackedTerrain")
                .info("Compact terrain indices active in the {} solid pass", shadow ? "shadow" : "main");
    }

    public static void finished() {
        submitting = false;
    }

    public static void delete() {
        COMPACT.delete();
    }
}
