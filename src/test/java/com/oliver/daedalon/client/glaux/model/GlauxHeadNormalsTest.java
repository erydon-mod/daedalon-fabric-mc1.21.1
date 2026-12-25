package com.oliver.daedalon.client.glaux.model;

import net.minecraft.client.render.VertexConsumer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class GlauxHeadNormalsTest {
    private static final float[] PADDED = {
            0, 0, 0,   1, 0, 0,   .1f, .1f,
            1, 0, 0,   0, 1, 0,   .2f, .1f,
            0, 1, 0,   0, 0, 1,   .1f, .2f,
            0, 1, 0,   0, 0, 1,   .1f, .2f
    };

    @Test void trianglePassRetainsCornerNormalsAndAtlasUvsAcrossFaces() {
        float[] data = Arrays.copyOf(PADDED, 64);
        System.arraycopy(PADDED, 0, data, 32, 32);
        data[32] += 2;
        List<Float> expected = new ArrayList<>();
        for (int i = 0; i < data.length; i += 32) {
            for (int j = 0; j < 24; j++) expected.add(data[i + j]);
        }
        assertEquals(expected, capture(data, true));
        expected.clear();
        for (float f : data) expected.add(f);
        assertEquals(expected, capture(data, false));
    }

    @Test void aRealFourthCornerInAnyLevelKeepsTheOriginalQuadPath() {
        var head = List.of(new GlauxHeadMeshes.Part("head", PADDED));
        assertTrue(new GlauxHeadMeshes(head, head, head).paddedTriangles());
        for (int component = 0; component < 8; component++) {
            float[] data = PADDED.clone();
            data[24 + component] += .5f;
            var replacement = List.of(head.get(0), new GlauxHeadMeshes.Part("feather_2", data));
            assertFalse(new GlauxHeadMeshes(replacement, head, head).paddedTriangles());
            assertFalse(new GlauxHeadMeshes(head, replacement, head).paddedTriangles());
            assertFalse(new GlauxHeadMeshes(head, head, replacement).paddedTriangles());
        }
    }

    private static List<Float> capture(float[] data, boolean triangles) {
        List<Float> vertices = new ArrayList<>();
        float[] corner = new float[8];
        VertexConsumer consumer = (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
                new Class<?>[]{VertexConsumer.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "vertex", "texture", "normal" -> {
                            if (method.getName().equals("vertex")) Arrays.fill(corner, Float.NaN);
                            int offset = method.getName().equals("vertex") ? 0 : method.getName().equals("normal") ? 3 : 6;
                            for (Object arg : args) corner[offset++] = ((Number)arg).floatValue();
                            // In 1.21.1 vertex() begins a new corner. The normal is the last emitted attribute.
                            if (method.getName().equals("normal")) for (float f : corner) vertices.add(f);
                        }
                        case "light" -> assertEquals(0xf000f0, args[0]);
                        case "overlay", "color" -> { }
                        default -> fail(method.getName());
                    }
                    return proxy;
                });
        new GlauxBlockEntityRenderer(null).emit(consumer, data, null, 0xf000f0, triangles);
        return vertices;
    }
}
