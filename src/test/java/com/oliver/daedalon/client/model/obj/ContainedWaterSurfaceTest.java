package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.AnthophorosFillProfile;
import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.FountainBowlModel;
import com.oliver.daedalon.block.FountainWaterShape;
import com.oliver.daedalon.block.LouterionBasinBlock;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

final class ContainedWaterSurfaceTest {
    private static final int COLOR = 0xFF2184AB;
    private static final RenderMaterial MATERIAL = (RenderMaterial) Proxy.newProxyInstance(
            RenderMaterial.class.getClassLoader(), new Class<?>[]{RenderMaterial.class},
            (proxy, method, args) -> { throw new AssertionError(method); });

    @Test void consecutivePlacementsChangeTheCropIncludingNegativeCoordinates() {
        for (var p : new BlockPos[]{BlockPos.ORIGIN, new BlockPos(-1023, 67, -15),
                new BlockPos(29999990, -63, 29999989)}) {
            int phase = ContentsTexturePhase.at(p);
            assertNotEquals(phase, ContentsTexturePhase.at(p.east()));
            assertNotEquals(phase, ContentsTexturePhase.at(p.up()));
            assertNotEquals(phase, ContentsTexturePhase.at(p.south()));
            assertEquals(phase, ContentsTexturePhase.at(p.east(4)));
        }
    }

    @Test void eachFillRetainsItsSilhouetteAndOneMetreWaterPixelScaleAtEveryPlacementPhase() {
        for (int phase = 0; phase < ContentsTexturePhase.COUNT; phase++) {
            for (var style : FountainBasinBlock.Style.values()) {
                for (var size : FountainBasinBlock.Size.values()) {
                    var outline = style.waterOutline();
                    if (outline != null) {
                        checkProfile(outline, size.modelScale(), phase, false);
                    } else {
                        float radius = style.waterHalfWidth(size), bevel = style.waterBevel(size);
                        var surface = ContainedWaterSurface.bevel(radius, bevel, phase);
                        assertSame(surface, ContainedWaterSurface.bevel(radius, bevel, phase));
                        check(surface, phase, 4 * radius * radius - 2 * Math.pow(radius - bevel, 2),
                                false, null, 1);
                    }
                }
            }
            for (var style : FountainBowlModel.Style.values()) {
                for (var size : FountainBowlModel.Size.values()) {
                    checkProfile(style.waterOutline(), size.diameter(), phase, false);
                }
            }
            for (var shape : new FountainWaterShape[]{FountainWaterShape.LOUTERION,
                    FountainWaterShape.PEGE_LOWER, FountainWaterShape.PEGE_UPPER}) {
                checkProfile(shape, 1, phase, true);
                checkProfile(shape, LouterionBasinBlock.LARGE_SCALE, phase, true);
            }
            for (int width = 2; width <= 4; width++) {
                var p = AnthophorosFillProfile.forWidth(width);
                var surface = ContainedWaterSurface.planter(p, phase);
                assertSame(surface, ContainedWaterSurface.planter(p, phase));
                check(surface, phase, 4 * p.halfWidth() * p.halfDepth(), false, null, 1);
            }
        }
    }

    private static void checkProfile(FountainWaterShape outline, float scale, int phase, boolean stationary) {
        double twiceArea = 0;
        for (int i = 0; i < outline.vertexCount(); i++) {
            int j = (i + 1) % outline.vertexCount();
            twiceArea += (double) outline.x(i) * outline.z(j) - (double) outline.z(i) * outline.x(j);
        }
        var surface = ContainedWaterSurface.profile(outline, scale, phase);
        assertSame(surface, ContainedWaterSurface.profile(outline, scale, phase));
        check(surface, phase, .5 * twiceArea * scale * scale * (1 - Math.pow(outline.innerFraction(), 2)), stationary, outline, scale);
    }

    private static void check(ContainedWaterSurface surface, int phase, double expectedArea,
                              boolean stationary, FountainWaterShape outline, float scale) {
        float height = 2.375F;
        int tag = stationary ? ShaderTerrainNormalBridge.stationaryWaterTag() : ShaderTerrainNormalBridge.containedWaterTag();
        var capture = new PlanterContentsSurfaceTest.CapturedMesh();
        surface.emit(capture.emitter, null, MATERIAL, height, COLOR, tag);
        double area = 0;
        for (var quad : capture.quads) {
            double uCell = Math.rint(quad.xyz[0][0] + ContentsTexturePhase.offset(phase) - quad.uv[0][0]);
            double vCell = Math.rint(quad.xyz[0][2] - quad.uv[0][1]);
            for (int i = 0; i < 4; i++) {
                assertEquals(quad.xyz[i][0] + ContentsTexturePhase.offset(phase) - uCell, quad.uv[i][0], 1e-6);
                assertEquals(quad.xyz[i][2] - vCell, quad.uv[i][1], 1e-6);
                for (float uv : quad.uv[i]) assertTrue(uv >= 0 && uv <= 1);
                assertEquals(height, quad.xyz[i][1]);
                assertArrayEquals(new float[]{0, 1, 0}, quad.normals[i]);
                assertEquals(COLOR, quad.colors[i]);
            }
            assertNull(quad.cullFace);
            assertEquals(Direction.UP, quad.nominalFace);
            assertSame(MATERIAL, quad.material);
            assertEquals(tag, quad.tag);
            assertEquals(1, quad.spriteBakes);
            assertEquals(MutableQuadView.BAKE_NORMALIZED, quad.bakeFlags);
            for (int i = 1; i <= 2; i++) {
                var a = quad.xyz[0]; var b = quad.xyz[i]; var c = quad.xyz[i + 1];
                double triangleArea = .5 * (((double) b[2] - a[2]) * ((double) c[0] - a[0])
                        - ((double) b[0] - a[0]) * ((double) c[2] - a[2]));
                assertTrue(triangleArea >= -1e-9, () -> "Clipped water must face upward, area " + triangleArea
                        + " at scale " + scale + " and phase " + phase);
                if (outline != null && triangleArea > 1e-9) {
                    assertTrue(outline.contains(((a[0] + b[0] + c[0]) / 3.0 - .5) / scale,
                            ((a[2] + b[2] + c[2]) / 3.0 - .5) / scale));
                }
                area += triangleArea;
            }
        }
        assertEquals(expectedArea, area, 2e-6, "The water must cover exactly the original footprint");
    }
}
