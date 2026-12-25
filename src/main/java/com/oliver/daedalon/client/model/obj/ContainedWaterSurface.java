package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.AnthophorosFillProfile;
import com.oliver.daedalon.block.FountainWaterShape;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Physical one-block repeats clipped to the actual waterline before atlas baking. */
final class ContainedWaterSurface {
    // All keys come from the fixed basin, bowl and planter sizes and four texture offsets.
    // Only X/Z and normalized UVs are retained. Sprite reloads, basin elevations and biome tint stay separate.
    private record Shape(FountainWaterShape outline, float scale, float halfWidth, float halfDepth,
                         float cornerCut, int phase) { }
    private static final Map<Shape, ContainedWaterSurface> CACHE = new ConcurrentHashMap<>();
    private final float[] quads;

    static ContainedWaterSurface profile(FountainWaterShape outline, float scale, int phase) {
        return CACHE.computeIfAbsent(new Shape(outline, scale, 0, 0, 0, phase), ContainedWaterSurface::new);
    }

    static ContainedWaterSurface bevel(float halfWidth, float bevel, int phase) {
        return CACHE.computeIfAbsent(new Shape(null, 1, halfWidth, halfWidth, halfWidth - bevel, phase),
                ContainedWaterSurface::new);
    }

    static ContainedWaterSurface planter(AnthophorosFillProfile profile, int phase) {
        return CACHE.computeIfAbsent(new Shape(null, 1, profile.halfWidth(), profile.halfDepth(), 0, phase),
                ContainedWaterSurface::new);
    }

    private ContainedWaterSurface(Shape shape) {
        var result = new FloatArrayList();
        float phase = ContentsTexturePhase.offset(shape.phase);
        if (shape.outline != null) {
            addMeasuredOutline(result, shape.outline, shape.scale, phase);
        } else {
            float left = .5F - shape.halfWidth, right = .5F + shape.halfWidth;
            float near = .5F - shape.halfDepth, far = .5F + shape.halfDepth;
            float cut = shape.cornerCut;
            var corners = new ArrayList<LanternWorldUv.Vertex>(8);
            corners.add(vertex(left, near + cut, phase));
            corners.add(vertex(left, far - cut, phase));
            if (cut > 0) {
                corners.add(vertex(left + cut, far, phase));
                corners.add(vertex(right - cut, far, phase));
            }
            corners.add(vertex(right, far - cut, phase));
            corners.add(vertex(right, near + cut, phase));
            if (cut > 0) {
                corners.add(vertex(right - cut, near, phase));
                corners.add(vertex(left + cut, near, phase));
            }
            add(result, corners);
        }
        quads = result.toFloatArray();
    }

    private static void addMeasuredOutline(FloatArrayList result, FountainWaterShape outline, float scale, float phase) {
        // The Pege's central stone crosses both waterlines. Clip each
        // annular sector independently so no water is drawn inside the stem.
        if (outline.innerFraction() > 0) {
            float inner = scale * outline.innerFraction();
            for (int i = 0; i < outline.vertexCount(); i++) {
                int j = (i + 1) % outline.vertexCount();
                add(result, List.of(
                        vertex(.5F + outline.x(i) * inner, .5F + outline.z(i) * inner, phase),
                        vertex(.5F + outline.x(j) * inner, .5F + outline.z(j) * inner, phase),
                        vertex(.5F + outline.x(j) * scale, .5F + outline.z(j) * scale, phase),
                        vertex(.5F + outline.x(i) * scale, .5F + outline.z(i) * scale, phase)));
            }
            return;
        }
        var center = vertex(.5F, .5F, phase);
        var arc = new ArrayList<LanternWorldUv.Vertex>();
        arc.add(center);
        for (int i = 0; i <= outline.vertexCount(); i++) {
            int index = i % outline.vertexCount();
            var next = vertex(.5F + outline.x(index) * scale, .5F + outline.z(index) * scale, phase);
            int last = arc.size() - 1;
            // Clip an entire convex sector in one pass. Keep the original fan boundary
            // at concave turns or before the sector sweeps 180 degrees through its centre.
            if (last >= 2 && (cross(arc.get(last - 1), arc.get(last), next) < 0
                    || cross(center, arc.get(1), next) <= 0)) {
                var boundary = arc.get(last);
                Collections.reverse(arc);
                add(result, arc);
                arc.clear();
                arc.add(center);
                arc.add(boundary);
            }
            arc.add(next);
        }
        Collections.reverse(arc);
        add(result, arc);
    }

    private static double cross(LanternWorldUv.Vertex a, LanternWorldUv.Vertex b, LanternWorldUv.Vertex c) {
        return ((double) b.x() - a.x()) * ((double) c.z() - a.z())
                - ((double) b.z() - a.z()) * ((double) c.x() - a.x());
    }

    private static LanternWorldUv.Vertex vertex(float x, float z, float phase) {
        return new LanternWorldUv.Vertex(x, 0, z, 0, 1, 0, (double) x + phase, z);
    }

    private static void add(FloatArrayList result, List<LanternWorldUv.Vertex> polygon) {
        for (var patch : LanternWorldUv.split(polygon, false)) {
            var vertices = patch.vertices();
            for (int i = 1; i + 1 < vertices.size(); i += 2) {
                var a = vertices.get(0);
                var b = vertices.get(i);
                var c = vertices.get(i + 1);
                var d = vertices.get(Math.min(i + 2, vertices.size() - 1));
                // Intersections land on float mesh positions. Drop a collinear or
                // inverted rounding sliver without discarding its neighbour.
                if (cross(a, b, c) >= 0) {
                    b = c;
                    c = d;
                    if (cross(a, b, c) >= 0) continue;
                } else if (cross(a, c, d) >= 0) {
                    d = c;
                }
                append(result, patch, a);
                append(result, patch, b);
                append(result, patch, c);
                append(result, patch, d);
            }
        }
    }

    private static void append(FloatArrayList result, LanternWorldUv.Patch patch, LanternWorldUv.Vertex vertex) {
        result.add(vertex.x());
        result.add(vertex.z());
        result.add(patch.u(vertex));
        result.add(patch.v(vertex));
    }

    void emit(QuadEmitter emitter, Sprite sprite, RenderMaterial material, float height, int color, int waterTag) {
        for (int start = 0; start < quads.length; start += 16) {
            for (int vertex = 0; vertex < 4; vertex++) {
                int index = start + vertex * 4;
                emitter.pos(vertex, quads[index], height, quads[index + 1]);
                emitter.uv(vertex, quads[index + 2], quads[index + 3]);
                emitter.normal(vertex, 0, 1, 0);
            }
            emitter.color(color, color, color, color);
            emitter.material(material);
            emitter.cullFace(null);
            emitter.nominalFace(Direction.UP);
            emitter.tag(waterTag);
            emitter.spriteBake(sprite, MutableQuadView.BAKE_NORMALIZED);
            emitter.emit();
        }
    }
}
