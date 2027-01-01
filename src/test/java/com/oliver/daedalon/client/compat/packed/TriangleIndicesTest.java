package com.oliver.daedalon.client.compat.packed;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

class TriangleIndicesTest {
    @Test
    void handlesBothCoreAndCompatibilityPolygonModes() {
        int[] modes = {-1, -2};
        int fill = 0x1B02, line = 0x1B01;
        assertTrue(TerrainProgram.filledPolygonMode(modes, dst -> dst[0] = fill));
        assertFalse(TerrainProgram.filledPolygonMode(modes, dst -> dst[0] = line));
        assertFalse(TerrainProgram.filledPolygonMode(modes, dst -> { dst[0] = fill; dst[1] = line; }));
        assertTrue(TerrainProgram.filledPolygonMode(modes, dst -> { dst[0] = fill; dst[1] = fill; }));
        assertFalse(TerrainProgram.filledPolygonMode(modes, dst -> {}));
    }

    @Test
    void checksAllShaderInputsAndOriginalTriangleOrder() {
        for (int stride : new int[] {20, 24, 28, 32, 36, 40}) {
            var data = ByteBuffer.allocate(3 * 4 * stride).order(ByteOrder.nativeOrder());
            int[] records = {1, 2, 3, 3, 4, 5, 6, 4, 7, 8, 7, 9};
            for (int v = 0; v < records.length; v++) data.putInt((v + 1) * stride - 4, records[v]);
            assertTrue(TriangleIndices.canKeepFirst(data, stride, 0, 12));
            data.put(3 * stride, (byte) 1);
            assertFalse(TriangleIndices.canKeepFirst(data, stride, 0, 12));
            assertTrue(TriangleIndices.canKeepFirst(data, stride, 4, 8));
            assertFalse(TriangleIndices.canKeepFirst(data, stride, 4, 12));
            assertFalse(TriangleIndices.canKeepFirst(data, stride, 4, 7));
        }
    }

    @Test
    void sharedBufferKeepsNativePrefixAndAddresses() {
        int quads = 65537;
        var bytes = ByteBuffer.allocate(9 * quads * 4).order(ByteOrder.nativeOrder());
        for (int i = 0; i < 6 * quads; i++) bytes.putInt(i * 4, i + 1);
        TriangleIndices.append(bytes, quads);
        for (int i = 0; i < 6 * quads; i++) assertEquals(i + 1, bytes.getInt(i * 4));
        for (int q = 0; q < quads; q++)
            for (int corner = 0; corner < 3; corner++)
                assertEquals(4 * q + corner, bytes.getInt(4 * (6 * quads + 3 * q + corner)));
        assertFalse(TriangleIndices.fitsExtendedBuffer(Integer.MAX_VALUE / 36 + 1));
    }

    @Test
    void copiedMaterialRangeRequiresMatchingOriginalVertexInterval() {
        var spans = new CertifiedSpans();
        var runs = TriangleRuns.inspect(ByteBuffer.allocate(512 * 40), 40, 0, 512);
        spans.reset(3);
        spans.record(0, 1024, 768, runs);
        spans.record(1, 0, 768, null);
        spans.record(2, 2048, 768, runs);
        spans.verifySlot(0, 1024, 768, 0);
        spans.verifySlot(1, 0, 768, 0);
        spans.verifySlot(2, 2048, 768, 64);
        spans.seal(3);
        assertEquals(0, spans.resolve(0, false, 1028, 6, 0));
        assertEquals(-1, spans.resolve(0, false, 0, 768, 0));
        assertEquals(-1, spans.resolve(0, false, 1028, 768, 0));
        assertEquals(-1, spans.resolve(2, false, 2048, 768, 0));
        assertEquals(-1, spans.resolve(0, true, 1024, 768, 4));
    }
}
