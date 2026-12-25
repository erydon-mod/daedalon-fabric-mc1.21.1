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
    private static MultiDrawBatch source, editing;
    private static GlTessellation tessellation;
    private static int[] selected, changedSlots = new int[0], originalCounts = new int[0];
    private static int changes;
    private static boolean solid, shadow, requested;
    private static boolean mainReported, shadowReported;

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

    public static void select(int[] faces) {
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
            byte certified =
                    (byte)
                            (selected != null && selected[i] > 0 && 6L * selected[i] == count
                                    ? 1
                                    : 0);
            RANGES.record(
                    slot++,
                    (int) SectionRenderDataUnsafe.getVertexOffset(section, i),
                    count,
                    certified);
            if (certified != 0) requested = true;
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

    public static boolean apply(GlTessellation actual, MultiDrawBatch batch) {
        if (!requested
                || editing != null
                || tessellation != actual
                || !TerrainProgram.permits(shadow)) return false;
        long offset = ((CompactIndexBuffer) indices).daedalon$triangleOffset();
        if (offset <= 0) return false;
        long capacity = offset / (6 * Integer.BYTES);
        if (changedSlots.length < batch.size) {
            changedSlots = new int[batch.size];
            originalCounts = new int[batch.size];
        }
        changes = 0;
        for (int i = 0; i < batch.size; i++) {
            long ptr = batch.pElementPointer + (long) Pointer.POINTER_SIZE * i;
            int base = MemoryUtil.memGetInt(batch.pBaseVertex + 4L * i);
            int count = MemoryUtil.memGetInt(batch.pElementCount + 4L * i);
            if (count / 6 > capacity
                    || (shadow && (base & 3) != 0)
                    || RANGES.resolve(
                                    i, batch == source, base, count, MemoryUtil.memGetAddress(ptr))
                            == 0) continue;
            changedSlots[changes] = i;
            originalCounts[changes++] = count;
            MemoryUtil.memPutInt(batch.pElementCount + 4L * i, count / 2);
            MemoryUtil.memPutAddress(ptr, offset);
        }
        if (changes == 0) return false;
        editing = batch;
        return true;
    }

    public static void submitted() {
        if (shadow ? shadowReported : mainReported) return;
        if (shadow) shadowReported = true;
        else mainReported = true;
        LoggerFactory.getLogger("Daedalon/PackedTerrain")
                .info("Compact terrain indices active in the {} solid pass", shadow ? "shadow" : "main");
    }

    public static void restore(MultiDrawBatch batch) {
        if (editing != batch) return;
        for (int j = 0; j < changes; j++) {
            int i = changedSlots[j];
            MemoryUtil.memPutInt(batch.pElementCount + 4L * i, originalCounts[j]);
            MemoryUtil.memPutAddress(batch.pElementPointer + (long) Pointer.POINTER_SIZE * i, 0);
        }
        editing = null;
        changes = 0;
    }
}
