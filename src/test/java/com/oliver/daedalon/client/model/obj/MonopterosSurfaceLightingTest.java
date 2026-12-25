package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.MonopterosBlock.Diameter;
import com.oliver.daedalon.client.model.obj.MonopterosSurfaceLighting.Side;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Proxy;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MonopterosSurfaceLightingTest {
    @ParameterizedTest
    @CsvSource({
            "FOUR,  1.616000, 1.228649, 1.563130",
            "SIX,   2.808728, 1.502375, 1.642573",
            "EIGHT, 2.732000, 2.047749, 2.626260"
    })
    void unlitDomeKeepsDaylightOnTheExposedCurve(Diameter diameter, float x, float y, float z) {
        // Vertices just above the eave of each packaged mesh straddle the skylight barrier.
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.BLOCK
                || MonopterosSurfaceLighting.insideSample(diameter, pos.getX(), pos.getY(), pos.getZ()) ? 0 : 15,
                BlockPos.ORIGIN);
        assertEquals(LightmapTextureManager.pack(0, 15), lighting.domeLightAt(diameter, Side.OUTSIDE, x, y, z));
    }

    @Test
    void exteriorInterpolatesRealShadeAndUndersideKeepsItsSkyGradient() {
        // At Y=2.5 the X=1 samples are inside, X=2 outside. Along Z the sky rises from 6 to 12.
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.BLOCK ? 0
                : pos.getX() == 1 ? 0 : 6 + 6 * pos.getZ(), BlockPos.ORIGIN);
        assertEquals(168, lighting.domeLightAt(Diameter.SIX, Side.OUTSIDE, 2, 2.5f, 1.25f) >>> 16); // 10.5
        assertEquals(84, lighting.domeLightAt(Diameter.SIX, Side.INSIDE, 2, 2.5f, 1.25f) >>> 16); // 5.25
    }

    @Test
    void oppositeRoofFacesKeepTheirOwnBlockLightInUniformDaylight() {
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.SKY ? 8
                : pos.getX() == 1 ? 12 : 3, BlockPos.ORIGIN);

        // At Y=2.5 the 6-m cavity separates the centres of X=1 and X=2.
        assertEquals(LightmapTextureManager.pack(12, 8), lighting.domeLightAt(Diameter.SIX, Side.INSIDE, 2, 2.5f, .5f));
        assertEquals(LightmapTextureManager.pack(3, 8), lighting.domeLightAt(Diameter.SIX, Side.OUTSIDE, 2, 2.5f, .5f));
        assertEquals(LightmapTextureManager.pack(12, 8), lighting.domeLightAt(Diameter.SIX, Side.INSIDE, 1.5f, 0, .5f));
    }

    @Test
    void undersideWithNoInnerCornerSamplesTowardsTheCavity() {
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.SKY ? 5
                : MonopterosSurfaceLighting.insideSample(Diameter.EIGHT, pos.getX(), pos.getY(), pos.getZ()) ? 11 : 1,
                BlockPos.ORIGIN);
        assertEquals(LightmapTextureManager.pack(11, 5), lighting.domeLightAt(Diameter.EIGHT, Side.INSIDE, 1.8f, 5, .5f));
        assertEquals(LightmapTextureManager.pack(1, 5), lighting.domeLightAt(Diameter.EIGHT, Side.OUTSIDE, 1.8f, 5, .5f));
    }

    @Test
    void surfaceNormalsIdentifyCrownEavesAndSlopedShell() {
        var diameter = Diameter.EIGHT;
        assertEquals(Side.OUTSIDE, MonopterosSurfaceLighting.surface(diameter, .5f, 5, .5f, 0, 1, 0));
        assertEquals(Side.INSIDE, MonopterosSurfaceLighting.surface(diameter, .5f, 4, .5f, 0, -1, 0));
        assertEquals(Side.INSIDE, MonopterosSurfaceLighting.surface(diameter, 4.4f, .2f, .5f, .1f, -.9f, 0));
        assertEquals(Side.OUTSIDE, MonopterosSurfaceLighting.surface(diameter, 3.8f, 3, .5f, .7f, .7f, 0));
        assertEquals(Side.INSIDE, MonopterosSurfaceLighting.surface(diameter, 3.8f, 3, .5f, -.7f, -.7f, 0));
    }

    @Test
    void rendererDoesNotRestoreTheOwnerBlockLightOrChangeOtherQuads() {
        int obj = ShaderTerrainNormalBridge.encodeObjTag(7);
        int roof = ShaderTerrainNormalBridge.markSampledBlockLightObjQuad(obj);
        assertTrue(ShaderTerrainNormalBridge.isObjQuad(roof));
        assertEquals(7, ShaderTerrainNormalBridge.decodeObjMaterialTag(roof));

        int[] channels = {32, 8, 0, 17};
        var quad = quad(roof, channels);
        DecorSurfaceLighting.saveBlockChannel(quad);
        int sky = 0x00F00000;
        Arrays.fill(channels, sky | 208);
        DecorSurfaceLighting.restoreBlockChannel(quad);
        assertArrayEquals(new int[]{sky | 32, sky | 8, sky, sky | 17}, channels);

        var ordinary = quad(obj, channels);
        DecorSurfaceLighting.saveBlockChannel(ordinary);
        Arrays.fill(channels, sky | 208);
        DecorSurfaceLighting.restoreBlockChannel(ordinary);
        assertArrayEquals(new int[]{sky | 208, sky | 208, sky | 208, sky | 208}, channels);
    }

    private static MutableQuadView quad(int tag, int[] light) {
        return (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "tag" -> tag;
                    case "lightmap" -> {
                        int vertex = (int) args[0];
                        if (args.length == 1) yield light[vertex];
                        light[vertex] = (int) args[1];
                        yield proxy;
                    }
                    default -> throw new AssertionError("Unexpected quad operation: " + method.getName());
                });
    }
}
