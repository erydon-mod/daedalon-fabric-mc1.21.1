package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.FriezeBlock;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.util.math.Direction;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Select one box projection for each nearly planar piece of architectural relief at bake time. */
final class ArchitecturalUv {
    private static final double SMOOTH = Math.cos(Math.toRadians(5));
    // A slightly wider choice than the largest normal component (at least 1/sqrt(3))
    // lets adjoining bevels share a basis, while keeping pixel aspect below 1.86.
    private static final double MIN_ALIGNMENT = .54;
    private static final int X = 1, Y = 2, Z = 4;

    private ArchitecturalUv() {}

    static Map<List<ObjMeshData.VertexRef>, Direction> bake(ObjMeshData mesh, List<ObjMeshData.Vec3> positions) {
        String path = mesh.objId().getPath();
        List<ObjMeshData.Face> faces = mesh.faces();
        if (path.endsWith("_frieze.obj")) {
            // Only the straight display section and caps use baked UVs. Placed
            // components have their own world projector and need no chart data.
            for (var style : FriezeBlock.Style.values()) {
                if (!path.equals("models/mesh/" + style.id() + "_frieze.obj")) continue;
                int section = style.displaySection();
                var display = Set.of("straight_" + section, "cap_left_" + section, "cap_right_" + section);
                return group(faces.stream().filter(f -> display.contains(f.objectName())).toList(), positions);
            }
        }
        if (path.startsWith("models/mesh/capital_") || path.startsWith("models/mesh/corbel_")
                || path.endsWith("_panel.obj")) return group(faces, positions);
        return Map.of();
    }

    private static Map<List<ObjMeshData.VertexRef>, Direction> group(List<ObjMeshData.Face> faces,
                                                                    List<ObjMeshData.Vec3> positions) {
        return group(faces, positions, SMOOTH, null);
    }

    /** A vessel keeps its continuous wrap everywhere except patches containing a stretched face. */
    static Map<List<ObjMeshData.VertexRef>, Direction> group(List<ObjMeshData.Face> faces,
                                                            List<ObjMeshData.Vec3> positions,
                                                            double minDot, BitSet stretched) {
        int count = faces.size();
        int[] parent = new int[count], allowed = new int[count];
        Arrays.fill(parent, -1);
        var normals = new Vector3d[count];
        var sums = new Vector3d[count];
        var edges = new Long2IntOpenHashMap(2 * count);
        edges.defaultReturnValue(-1);
        for (int i = 0; i < count; i++) {
            var face = faces.get(i);
            if (!face.isTriangle()) continue;
            var refs = face.vertices();
            var a = positions.get(refs.get(0).positionIndex());
            var b = positions.get(refs.get(1).positionIndex());
            var c = positions.get(refs.get(2).positionIndex());
            var area = new Vector3d(b.x() - a.x(), b.y() - a.y(), b.z() - a.z())
                    .cross(c.x() - a.x(), c.y() - a.y(), c.z() - a.z());
            if (area.lengthSquared() <= 1e-24) continue;
            sums[i] = area;
            var n = normals[i] = new Vector3d(area).normalize();
            allowed[i] = (Math.abs(n.x) >= MIN_ALIGNMENT ? X : 0)
                    | (Math.abs(n.y) >= MIN_ALIGNMENT ? Y : 0) | (Math.abs(n.z) >= MIN_ALIGNMENT ? Z : 0);
            for (int edge = 0; edge < 3; edge++) {
                int p = refs.get(edge).positionIndex(), q = refs.get((edge + 1) % 3).positionIndex();
                long key = ((long) Math.min(p, q) << 32) | Math.max(p, q);
                int j = edges.put(key, i);
                if (j < 0 || n.dot(normals[j]) < minDot || !face.objectName().equals(faces.get(j).objectName())) continue;
                int first = root(parent, i), second = root(parent, j);
                int common = allowed[first] & allowed[second];
                if (first == second || common == 0) continue;
                // Negative root entries count the faces in each patch. Keep the
                // larger root and the area-weighted normal of the entire patch.
                if (parent[first] > parent[second]) {
                    int swap = first; first = second; second = swap;
                }
                parent[first] += parent[second];
                parent[second] = first;
                allowed[first] = common;
                sums[first].add(sums[second]);
                if (stretched != null && stretched.get(second)) stretched.set(first);
            }
        }
        var result = new IdentityHashMap<List<ObjMeshData.VertexRef>, Direction>(count);
        for (int i = 0; i < count; i++) {
            if (normals[i] == null) continue;
            int r = root(parent, i);
            if (stretched != null && !stretched.get(r)) continue;
            var n = sums[r];
            double x = (allowed[r] & X) == 0 ? 0 : Math.abs(n.x);
            double y = (allowed[r] & Y) == 0 ? 0 : Math.abs(n.y);
            double z = (allowed[r] & Z) == 0 ? 0 : Math.abs(n.z);
            Direction basis = x >= y && x >= z ? (n.x >= 0 ? Direction.EAST : Direction.WEST)
                    : y >= z ? (n.y >= 0 ? Direction.UP : Direction.DOWN)
                    : (n.z >= 0 ? Direction.SOUTH : Direction.NORTH);
            result.put(faces.get(i).vertices(), basis);
        }
        return result;
    }

    private static int root(int[] parent, int i) {
        while (parent[i] >= 0) i = parent[i];
        return i;
    }
}
