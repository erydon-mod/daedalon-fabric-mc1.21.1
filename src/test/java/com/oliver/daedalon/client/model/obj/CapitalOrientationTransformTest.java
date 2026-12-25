package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.CapitalOrientation;
import com.oliver.daedalon.block.CapitalBlock;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import static org.junit.jupiter.api.Assertions.*;

final class CapitalOrientationTransformTest {
    @Test void additionalUniformFitKeepsTheExistingTopAndMovesTheBaseDown() {
        for (CapitalBlock.Size size : CapitalBlock.Size.values()) for (CapitalOrientation turn : CapitalOrientation.values()) {
            float top = size == CapitalBlock.Size.DOUBLE ? 2 : 1;
            float fit = 1.75F;
            float[][] points = {{.5F, 1, .5F}, {.5F, 0, .5F}, {1, .5F, .5F}, {.5F, .5F, 1}};
            float[][] normals = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {0, 0, 1}};
            MutableQuadView quad = (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                    new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "x", "y", "z" -> points[(int) args[0]]["xyz".indexOf(method.getName())];
                        case "normalX", "normalY", "normalZ" -> normals[(int) args[0]]["XYZ".indexOf(method.getName().charAt(6))];
                        case "hasNormal" -> true;
                        case "pos", "normal" -> {
                            float[] target = (method.getName().equals("pos") ? points : normals)[(int) args[0]];
                            for (int axis = 0; axis < 3; axis++) target[axis] = (float) args[axis + 1];
                            yield proxy;
                        }
                        case "cullFace", "nominalFace" -> args == null || args.length == 0 ? Direction.UP : proxy;
                        default -> throw new AssertionError("Placed fit must not alter UVs or vertex channels: " + method.getName());
                    });
            CapitalOrientationTransform.forSize(turn, size, fit).transform(quad);
            assertArrayEquals(new float[]{top * .5F, top, top * .5F}, points[0], 1e-6F);
            assertEquals(top * (1 - fit), points[1][1], 1e-6F);
            assertEquals(top * fit * .5F, distance(points[2], points[3]) / Math.sqrt(2), 1e-6);
            assertArrayEquals(new float[]{0, 1, 0}, normals[0], 1e-6F);
            assertEquals(turn.cosine, normals[2][0]);
            assertEquals(turn.sine, normals[2][2]);
            assertSame(CapitalOrientationTransform.forSize(turn, size),
                    CapitalOrientationTransform.forSize(turn, size, 1));
        }
        for (float invalid : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> CapitalOrientationTransform.forSize(
                    CapitalOrientation.STRAIGHT, CapitalBlock.Size.STANDARD, invalid));
    }

    private static double distance(float[] a, float[] b) {
        double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @Test
    void standaloneDoubleCapitalDoublesItsPhysicalAndTextureSpanWithinEveryAtlasPhase() {
        float[][] point = {{1F, 1F, 0.5F}, {0F, 0F, 0F}, {0F, 0F, 0F}, {0F, 0F, 0F}};
        float[][] uv = {{1, 1}, {0, 0}, {.25F, .5F}, {.5F, .75F}};
        MutableQuadView quad = (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "x" -> point[(int) args[0]][0];
                    case "y" -> point[(int) args[0]][1];
                    case "z" -> point[(int) args[0]][2];
                    case "u", "v" -> uv[(int) args[0]][method.getName().equals("u") ? 0 : 1];
                    case "uv" -> {
                        uv[(int) args[0]] = new float[]{(float) args[1], (float) args[2]};
                        yield proxy;
                    }
                    case "hasNormal" -> false;
                    case "pos" -> {
                        int vertex = (int) args[0];
                        for (int axis = 0; axis < 3; axis++) point[vertex][axis] = (float) args[axis + 1];
                        yield proxy;
                    }
                    case "cullFace", "nominalFace" -> args == null || args.length == 0 ? Direction.UP : proxy;
                    default -> throw new AssertionError("Unexpected quad operation: " + method.getName());
                });
        assertTrue(CapitalOrientationTransform.forStandalone(CapitalOrientation.STRAIGHT,
                CapitalBlock.Size.DOUBLE).transform(quad));
        assertArrayEquals(new float[]{2F, 2F, 1F}, point[0]);
        assertArrayEquals(new float[]{.5F, 1}, uv[2]);
        assertArrayEquals(new float[]{1, 1.5F}, uv[3]);
        var layout = WorldTexturePhase.blockSurface();
        for (int phase = 0; phase < layout.phaseCount(); phase++) {
            assertEquals(2F / 12, layout.mapU(uv[0][0], phase) - layout.mapU(uv[1][0], phase), 1e-6);
            assertEquals(2F / 6, layout.mapV(uv[0][1]) - layout.mapV(uv[1][1]), 1e-6);
            for (float[] sample : uv) {
                assertTrue(layout.mapU(sample[0], phase) >= 0 && layout.mapU(sample[0], phase) <= 1);
                assertTrue(layout.mapV(sample[1]) >= 0 && layout.mapV(sample[1]) <= 1);
            }
        }
    }

    @Test
    void rotatesPositionsAndNormalsWithoutTouchingUvsOrOtherVertexData() {
        double inset = Math.sqrt(0.5) / 2;
        double high = 0.5 + inset, low = 0.5 - inset;
        double[][] expected = {{1, 0.5}, {high, high}, {0.5, 1}, {low, high},
                {0, 0.5}, {low, low}, {0.5, 0}, {high, low}};
        CapitalOrientation[] turns = CapitalOrientation.values();
        assertEquals(expected.length, turns.length);
        for (int i = 1; i < turns.length; i++) {
            float[][] points = {{1, 0.2F, 0.5F}, {1, 0.9F, 0.5F}, {1, 0.8F, 0.9F}, {1, 0.1F, 0.9F}};
            float[][] normals = {{1, 0, 0}, {1, 0, 0}, {1, 0, 0}, {1, 0, 0}};
            Direction[] cull = {Direction.EAST}, nominal = {Direction.EAST};
            MutableQuadView quad = (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                    new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> {
                        String name = method.getName();
                        return switch (name) {
                            case "x", "y", "z" -> points[(int) args[0]]["xyz".indexOf(name)];
                            case "normalX", "normalY", "normalZ" -> normals[(int) args[0]]["XYZ".indexOf(name.charAt(6))];
                            case "hasNormal" -> true;
                            case "pos", "normal" -> {
                                float[] target = (name.equals("pos") ? points : normals)[(int) args[0]];
                                for (int axis = 0; axis < 3; axis++) target[axis] = (float) args[axis + 1];
                                yield proxy;
                            }
                            case "cullFace", "nominalFace" -> {
                                Direction[] target = name.equals("cullFace") ? cull : nominal;
                                if (args == null || args.length == 0) yield target[0];
                                target[0] = (Direction) args[0]; yield proxy;
                            }
                            default -> throw new AssertionError("Rotation must not alter UVs, colours, light or tags: " + name);
                        };
                    });
            var transform = CapitalOrientationTransform.forOrientation(turns[i]);
            assertSame(transform, CapitalOrientationTransform.forOrientation(turns[i]));
            assertTrue(transform.transform(quad));
            assertEquals(expected[i][0], points[0][0], 1e-6);
            assertEquals(expected[i][1], points[0][2], 1e-6);
            assertEquals(0.2F, points[0][1]);
            assertEquals(2 * (expected[i][0] - 0.5), normals[0][0], 1e-6);
            assertEquals(2 * (expected[i][1] - 0.5), normals[0][2], 1e-6);
            assertNull(cull[0], "Rotated overhangs must not be culled against an adjacent block");
        }
        assertNull(CapitalOrientationTransform.forOrientation(CapitalOrientation.STRAIGHT));
    }
}
