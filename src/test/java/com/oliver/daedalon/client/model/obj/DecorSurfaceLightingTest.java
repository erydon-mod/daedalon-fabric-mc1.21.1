package com.oliver.daedalon.client.model.obj;

import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.ToIntBiFunction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class DecorSurfaceLightingTest {
    private static final BlockPos ORIGIN = new BlockPos(-33, -17, -32);

    @Test
    void interpolatesBlockAndSkyLightIndependentlyAroundNegativeWorldPosition() {
        var lighting = new DecorSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);

        assertEquals(LightmapTextureManager.pack(8, 3), lighting.lightAt(1.0F, 1.5F, -1.0F));
        assertEquals(LightmapTextureManager.pack(7, 7), lighting.lightAt(0.75F, 1.0F, 0.75F));

        int fractional = lighting.lightAt(0.625F, 0.75F, 0.5F);
        assertEquals(104, fractional & 0xFFFF, "Block light must retain 6.5 light levels");
        assertEquals(108, fractional >>> 16, "Sky light must retain 6.75 light levels");
    }

    @Test
    void samplesTallAndWideGeometryAcrossAnOwnerSectionBoundary() {
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.BLOCK
                ? pos.getY() - ORIGIN.getY() : 7 + pos.getX() - ORIGIN.getX(), ORIGIN);

        assertEquals(LightmapTextureManager.pack(6, 11), lighting.lightAt(4.5F, 6.5F, -3.5F));
        assertEquals(LightmapTextureManager.pack(5, 3), lighting.lightAt(-3.5F, 5.5F, 4.5F));
    }

    @Test
    void constantLightMatchesInterpolationEverywhereInsideTheBounds() {
        Box bounds = new Box(-.4, 1.14, -.4, 1.4, 2.12, 1.4);
        var uniform = new DecorSurfaceLighting((type, pos) -> type == LightType.BLOCK ? 4 : 15, ORIGIN);
        var gradient = new DecorSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);

        assertEquals(LightmapTextureManager.pack(4, 15), uniform.uniformLight(bounds));
        assertEquals(uniform.lightAt(-.4F, 1.89F, .6F), uniform.uniformLight(bounds));
        assertEquals(-1, gradient.uniformLight(bounds));
    }

    @Test
    void readsEachChannelOncePerCellAcrossRepeatedVertices() {
        Set<LightQuery> queries = new HashSet<>();
        var lighting = new DecorSurfaceLighting(gradientView(queries), ORIGIN);

        lighting.lightAt(0.75F, 0.75F, 0.75F);
        lighting.lightAt(1.25F, 1.25F, 1.25F);
        assertEquals(16, queries.size(), "Eight interpolation corners with two light channels each");
    }

    @Test
    void appliesLocalLightToEachVertexAndKeepsHigherAuthoredChannels() {
        var lighting = new DecorSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);
        int[] light = {LightmapTextureManager.pack(5, 0), 0, 0, LightmapTextureManager.pack(0, 10)};

        assertTrue(lighting.transform(quad(light, false)));
        assertArrayEquals(new int[]{
                LightmapTextureManager.pack(5, 7), LightmapTextureManager.pack(4, 7),
                LightmapTextureManager.pack(6, 7), LightmapTextureManager.pack(8, 10)
        }, light);
    }

    @Test
    void continuousShaftJoinKeepsOneBlockLightSampleDespiteDifferentOwnerBrightness() {
        ToIntBiFunction<LightType, BlockPos> light = (type, pos) -> type == LightType.SKY ? 6
                : pos.getY() == ORIGIN.getY() ? 12 : 4;
        var lower = new DecorSurfaceLighting(light, ORIGIN);
        var upper = new DecorSurfaceLighting(light, ORIGIN.up());
        int lowerTop = lower.lightAt(.5f, 1, .5f);
        int upperBottom = upper.lightAt(.5f, 0, .5f);
        assertEquals(LightmapTextureManager.pack(8, 6), lowerTop);
        assertEquals(lowerTop, upperBottom);

        int tag = ShaderTerrainNormalBridge.markSampledBlockLightObjQuad(ShaderTerrainNormalBridge.encodeObjTag(3));
        assertEquals(3, ShaderTerrainNormalBridge.decodeObjMaterialTag(tag));
        assertEquals(LightmapTextureManager.pack(8, 11), afterNativeShade(tag, lowerTop, LightmapTextureManager.pack(12, 11)));
        assertEquals(LightmapTextureManager.pack(8, 14), afterNativeShade(tag, upperBottom, LightmapTextureManager.pack(4, 14)));
    }

    @Test
    void solidDecorRetainsLightFalloffAboveABrightBaseAndNativeSky() {
        ToIntBiFunction<LightType, BlockPos> torch = (type, pos) -> type == LightType.SKY ? 6
                : 14 - (pos.getY() - ORIGIN.getY());
        int owner = LightmapTextureManager.pack(14, 11);
        for (boolean preserve : new boolean[]{false, true}) {
            var lighting = new DecorSurfaceLighting(torch, ORIGIN, preserve);
            int[] light = new int[4];
            var figure = quad(light, false, ShaderTerrainNormalBridge.encodeObjTag(3),
                    new float[]{.5f, 1.5f, 2.5f, 2.5f});
            assertTrue(lighting.transform(figure));
            assertEquals(3, ShaderTerrainNormalBridge.decodeObjMaterialTag(figure.tag()));
            assertEquals(preserve, ShaderTerrainNormalBridge.preservesBlockLight(figure.tag()));

            DecorSurfaceLighting.saveBlockChannel(figure);
            // Both Indigo and Sodium take maxBrightness before returning from shadeQuad.
            Arrays.setAll(light, i -> DecorSurfaceLighting.brighter(light[i], owner));
            DecorSurfaceLighting.restoreBlockChannel(figure);
            assertArrayEquals(new int[]{owner, LightmapTextureManager.pack(preserve ? 13 : 14, 11),
                    LightmapTextureManager.pack(preserve ? 12 : 14, 11),
                    LightmapTextureManager.pack(preserve ? 12 : 14, 11)}, light);
        }
    }

    @Test
    void horizontalLampGradientReversesAcrossStoneEvenWhenTheOwnerIsBrighter() {
        for (int direction : new int[]{1, -1}) {
            var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.SKY ? 6
                    : 9 + direction * (pos.getX() - ORIGIN.getX()), ORIGIN, true);
            int[] light = new int[4];
            var face = quad(light, false, ShaderTerrainNormalBridge.encodeObjTag(5));
            assertTrue(lighting.transform(face));
            assertTrue(ShaderTerrainNormalBridge.preservesBlockLight(face.tag()));
            for (int i = 0; i < 4; i++) {
                int nativeLight = LightmapTextureManager.pack(14, 12);
                int expected = LightmapTextureManager.pack(9 + direction * (i - 2), 12);
                assertEquals(expected, afterNativeShade(face.tag(), light[i], nativeLight));
                assertEquals(expected, DecorSurfaceLighting.withLocalBlockLight(nativeLight, light[i]));
            }
        }
    }

    @Test
    void adjacentFacesAtTheSameCornerFollowALampOnEitherSideAtConstantSky() {
        for (int direction : new int[]{1, -1}) {
            var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.SKY
                    ? 8 + pos.getY() - ORIGIN.getY() : 9 + direction * (pos.getX() - ORIGIN.getX()), ORIGIN, true);
            int centre = LightmapTextureManager.pack(9, 8);
            assertEquals(centre + 8 * direction, lighting.surfaceLightAt(.5f, .5f, .5f, 1, 0, 0));
            assertEquals(centre - 8 * direction, lighting.surfaceLightAt(.5f, .5f, .5f, -1, 0, 0));
            assertEquals(centre, lighting.surfaceLightAt(.5f, .5f, .5f, 0, 1, 0));
            assertEquals(centre, lighting.surfaceLightAt(.5f, .5f, .5f, 0, 0, 1));
        }
    }

    @Test
    void ordinaryLightingDoesNotOverwriteWaterGlazingOrFlameShaderTags() {
        var lighting = new DecorSurfaceLighting((type, pos) -> 7, ORIGIN, true);
        for (int tag : new int[]{ShaderTerrainNormalBridge.containedWaterTag(),
                ShaderTerrainNormalBridge.stationaryWaterTag(), ShaderTerrainNormalBridge.encodeGlazingObjTag(4),
                ShaderTerrainNormalBridge.encodeFlameObjTag(1), 0}) {
            var face = quad(new int[4], false, tag);
            assertTrue(lighting.transform(face));
            assertEquals(tag, face.tag());
        }
    }

    @Test
    void litLanternKeepsSelfLightOffOnlyTheMarkedExteriorThroughNativeShading() {
        int stone = ShaderTerrainNormalBridge.lanternSurfaceTag(3, Direction.UP, false);
        int outside = ShaderTerrainNormalBridge.lanternSurfaceTag(3, Direction.UP, true);
        for (int level : new int[]{10, 15}) {
            var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.SKY ? 6
                    : level - pos.getManhattanDistance(ORIGIN), ORIGIN, level);
            int[] light = new int[4];
            var shell = quad(light, false, outside, new float[]{0, .25f, -.75f, 1.25f});
            assertTrue(lighting.transform(shell));
            assertTrue(ShaderTerrainNormalBridge.preservesBlockLight(shell.tag()));
            assertEquals(3, ShaderTerrainNormalBridge.decodeObjMaterialTag(shell.tag()));
            for (int value : light) {
                assertEquals(LightmapTextureManager.pack(0, 6), value);
                assertEquals(LightmapTextureManager.pack(0, 11),
                        afterNativeShade(shell.tag(), value, LightmapTextureManager.pack(level, 11)));
            }
            for (int tag : new int[]{stone, ShaderTerrainNormalBridge.encodeGlazingObjTag(1)}) {
                int[] inner = new int[4];
                var face = quad(inner, false, tag);
                assertTrue(lighting.transform(face));
                assertEquals(tag, face.tag());
                assertEquals(LightmapTextureManager.pack(level, 6), inner[2]);
            }
        }
    }

    @Test
    void lanternReconstructsNearbyTorchFalloffAndReusesBoundedSamples() {
        int tag = ShaderTerrainNormalBridge.lanternSurfaceTag(3, Direction.SOUTH, true);
        BlockPos torch = ORIGIN.east(2);
        for (int level : new int[]{10, 15}) {
            Set<LightQuery> queries = new HashSet<>();
            var lighting = new DecorSurfaceLighting((type, pos) -> {
                assertTrue(queries.add(new LightQuery(type, pos.toImmutable())));
                return type == LightType.SKY ? 6 : Math.max(level - pos.getManhattanDistance(ORIGIN),
                        14 - pos.getManhattanDistance(torch));
            }, ORIGIN, level);
            for (int pass = 0; pass < 2; pass++) {
                int[] light = new int[4];
                assertTrue(lighting.transform(quad(light, false, tag, new float[]{.5f, .5f, .25f, .5f})));
                assertArrayEquals(new int[]{LightmapTextureManager.pack(10, 6), LightmapTextureManager.pack(11, 6),
                        LightmapTextureManager.pack(12, 6) - 4, LightmapTextureManager.pack(13, 6)}, light);
            }
            assertEquals(2 * 5 * 5 * 5, queries.size());
        }
    }

    @Test
    void adjacentTorchTiedWithBrightLanternStopsAtDarkBarrier() {
        var field = new LanternExteriorLight(
                (x, y, z) -> x == 1 ? 0 : 15 - Math.abs(x) - Math.abs(y) - Math.abs(z),
                (x, y, z) -> x == -1 && y == 0 && z == 0 ? 14 : 0);
        field.rebuild(15);
        assertEquals(14, field.sample(-1, 0, 0));
        assertEquals(13, field.sample(0, 0, 0));
        assertEquals(0, field.sample(1, 0, 0));
        assertEquals(0, field.sample(2, 0, 0));
    }

    @Test
    void lanternLeavesExternalOnlyPreviewLightingAlone() {
        for (int level : new int[]{0, 10, 15}) {
            var lighting = new DecorSurfaceLighting(gradientView(new HashSet<>()), ORIGIN, level);
            int tag = ShaderTerrainNormalBridge.lanternSurfaceTag(3, Direction.EAST, true);
            int[] light = new int[4];
            var face = quad(light, false, tag);
            assertTrue(lighting.transform(face));
            assertFalse(ShaderTerrainNormalBridge.preservesBlockLight(face.tag()));
            assertArrayEquals(new int[]{LightmapTextureManager.pack(2, 7), LightmapTextureManager.pack(4, 7),
                    LightmapTextureManager.pack(6, 7), LightmapTextureManager.pack(8, 7)}, light);
        }
    }

    @Test
    void leavesEmissiveLightToTheRenderer() {
        var lighting = new DecorSurfaceLighting((type, pos) -> {
            throw new AssertionError("Emissive geometry should skip world light");
        }, ORIGIN);
        int[] light = new int[4];

        assertTrue(lighting.transform(quad(light, true)));
        assertArrayEquals(new int[4], light);
    }

    private static MutableQuadView quad(int[] light, boolean emissive) {
        return quad(light, emissive, 0);
    }

    private static int afterNativeShade(int tag, int sampled, int owner) {
        int[] light = {sampled, sampled, sampled, sampled};
        var quad = quad(light, false, tag);
        DecorSurfaceLighting.saveBlockChannel(quad);
        Arrays.fill(light, DecorSurfaceLighting.brighter(sampled, owner));
        DecorSurfaceLighting.restoreBlockChannel(quad);
        return light[0];
    }

    private static MutableQuadView quad(int[] light, boolean emissive, int tag) {
        return quad(light, emissive, tag, new float[]{.5f, .5f, .5f, .5f});
    }

    private static MutableQuadView quad(int[] light, boolean emissive, int initialTag, float[] y) {
        int[] tag = {initialTag};
        float[] x = {-1.5F, -0.5F, 0.5F, 1.5F};
        var material = (RenderMaterial) Proxy.newProxyInstance(RenderMaterial.class.getClassLoader(),
                new Class<?>[]{RenderMaterial.class}, (proxy, method, args) -> emissive);
        return (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "material" -> material;
                    case "hasNormal" -> false;
                    case "tag" -> {
                        if (args == null) yield tag[0];
                        tag[0] = (int) args[0];
                        yield proxy;
                    }
                    case "x" -> x[(int) args[0]];
                    case "y" -> y[(int) args[0]];
                    case "z" -> 0.5F;
                    case "lightmap" -> {
                        int vertex = (int) args[0];
                        if (args.length == 1) yield light[vertex];
                        light[vertex] = (int) args[1];
                        yield proxy;
                    }
                    default -> throw new AssertionError("Unexpected quad operation: " + method.getName());
                });
    }

    private static ToIntBiFunction<LightType, BlockPos> gradientView(Set<LightQuery> queries) {
        return (type, cursor) -> {
            BlockPos position = cursor.toImmutable();
            assertTrue(queries.add(new LightQuery(type, position)), "Repeated light query at " + position);

            int x = position.getX() - ORIGIN.getX();
            int y = position.getY() - ORIGIN.getY();
            int z = position.getZ() - ORIGIN.getZ();
            return switch (type) {
                case BLOCK -> 6 + 2 * x + y;
                case SKY -> 7 - y + 2 * z;
            };
        };
    }

    private record LightQuery(LightType type, BlockPos position) { }
}
