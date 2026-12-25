package com.oliver.daedalon.client.model.obj;

import org.joml.Intersectiond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;

/** Direct flame visibility in the shared OBJ, before any mount, scale or facing transform. */
final class LanternStoneLighting {
    private LanternStoneLighting() {}

    static BitSet exterior(ObjMeshData data) {
        var exterior = new BitSet();
        classify(data, "pier_stone", "pier_flame", exterior);
        classify(data, "hanging_stone", "hanging_flame", exterior);
        return exterior;
    }

    private static void classify(ObjMeshData data, String stone, String flame, BitSet exterior) {
        var source = new Vector3d();
        int corners = 0;
        var faces = new ArrayList<Triangle>();
        for (int i = 0; i < data.faces().size(); i++) {
            var face = data.faces().get(i);
            var vertices = face.vertices();
            if (face.objectName().equals(flame)) {
                for (var vertex : vertices) {
                    source.add(point(data, vertex));
                    corners++;
                }
            } else if (face.objectName().equals(stone) && face.material().equals("stone")) {
                var a = point(data, vertices.get(0));
                var b = point(data, vertices.get(1));
                var c = point(data, vertices.get(2));
                faces.add(new Triangle(i, a, b, c, new Vector3d(a).add(b).add(c).div(3)));
            }
        }
        if (faces.isEmpty() || corners == 0) return;
        source.div(corners);
        var tree = new Bounds(faces.toArray(Triangle[]::new), 0, faces.size());
        var ray = new Vector3d();
        var normal = new Vector3d();
        var edge = new Vector3d();
        for (var face : faces) {
            face.center.sub(source, ray);
            face.b.sub(face.a, normal).cross(face.c.sub(face.a, edge));
            // Inward-facing mouldings can still be behind the chamber floor or roof.
            if (normal.dot(ray) >= 0 || tree.blocks(source, ray)) exterior.set(face.index);
        }
    }

    private static Vector3d point(ObjMeshData data, ObjMeshData.VertexRef vertex) {
        var p = data.positions().get(vertex.positionIndex());
        return new Vector3d(p.x(), p.y(), p.z());
    }

    private record Triangle(int index, Vector3d a, Vector3d b, Vector3d c, Vector3d center) {}

    /** Temporary spatial index for bake-time rays. Only the face bits survive classification. */
    private static final class Bounds {
        private final Vector3d min = new Vector3d(Double.POSITIVE_INFINITY);
        private final Vector3d max = new Vector3d(Double.NEGATIVE_INFINITY);
        private final Bounds left, right;
        private final Triangle[] leaf;

        Bounds(Triangle[] faces, int start, int end) {
            for (int i = start; i < end; i++) {
                var t = faces[i];
                min.min(t.a).min(t.b).min(t.c);
                max.max(t.a).max(t.b).max(t.c);
            }
            // Give planar groups a non-zero thickness for the ray/box test.
            min.sub(1e-8, 1e-8, 1e-8);
            max.add(1e-8, 1e-8, 1e-8);
            if (end - start <= 8) {
                leaf = Arrays.copyOfRange(faces, start, end);
                left = right = null;
            } else {
                int axis = new Vector3d(max).sub(min).maxComponent();
                Arrays.sort(faces, start, end, Comparator.comparingDouble(t -> t.center.get(axis)));
                int mid = (start + end) >>> 1;
                left = new Bounds(faces, start, mid);
                right = new Bounds(faces, mid, end);
                leaf = null;
            }
        }

        boolean blocks(Vector3d source, Vector3d ray) {
            if (!Intersectiond.testRayAab(source, ray, min, max)) return false;
            if (leaf == null) return left.blocks(source, ray) || right.blocks(source, ray);
            for (var t : leaf) {
                double hit = Intersectiond.intersectRayTriangle(source, ray, t.a, t.b, t.c, 1e-14);
                // The target's own centroid lies at ray parameter 1.
                if (hit > 0 && hit < 1 - 1e-7) return true;
            }
            return false;
        }
    }
}
