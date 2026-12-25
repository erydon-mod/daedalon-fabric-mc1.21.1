package com.oliver.daedalon.client.model.obj;

import net.minecraft.util.Identifier;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ArchitecturalUvTest {
    @Test
    void sharedArchitecturalPlanesRemoveLargeJumpsOnSmoothEdgesAndLimitStretch() throws Exception {
        var resources = MeshTestResources.packaged();
        int previousJumps = 0, previousStretched = 0, checked = 0;
        for (String model : List.of("capital_byzantine", "capital_corinthian", "capital_gothic", "capital_greek_ionic",
                "capital_roman_composite", "capital_tuscan", "corbel_baroque", "corbel_corinthian", "corbel_georgian",
                "corbel_ionic", "corbel_renaissance", "byzantine_panel", "corinthian_panel", "georgian_panel",
                "gothic_panel", "renaissance_panel", "byzantine_frieze", "corinthian_frieze", "gothic_frieze", "ionic_frieze")) {
            var definition = ObjMeshDefinition.load(resources, new Identifier("daedalon", "models/mesh/" + model + ".json"));
            var data = ObjMeshParser.parse(resources, definition);
            var positions = MeshTestResources.transformed(definition, data);
            double span = Math.max(ObjMeshData.Bounds.of(positions).largestSpan(), definition.boxProjectionSpan());
            var layout = model.startsWith("capital_") ? WorldTexturePhase.blockSurface() : WorldTexturePhase.detailedSurface();
            var original = new MeshTestResources.FaceMapper(definition, data, positions, layout, false);
            var updated = new MeshTestResources.FaceMapper(definition, data, positions, layout);
            int section = model.equals("gothic_frieze") ? 0 : 1;
            var held = Set.of("straight_" + section, "cap_left_" + section, "cap_right_" + section);
            var edges = new HashMap<Long, Edge>();
            int jumps = 0, triangles = 0;
            for (var face : data.faces()) {
                if (model.endsWith("_frieze") && !held.contains(face.objectName())) continue;
                var after = updated.read(face);
                if (after == null) continue;
                var before = original.read(face);
                assertEquals(before.nominal(), after.nominal(), "Lighting face changed");
                triangles++;
                var refs = face.vertices();
                var a = positions.get(refs.get(0).positionIndex());
                var b = positions.get(refs.get(1).positionIndex());
                var c = positions.get(refs.get(2).positionIndex());
                var ab = difference(b, a);
                var ac = difference(c, a);
                // Orthogonal box projection contracts one axis only. Compare the
                // resulting area with the actual triangle, allowing float UV rounding.
                double roundoff = 3e-7 * span * (ab.length() + ac.length());
                double area = ab.cross(ac).length();
                if (uvArea(before) * span * span + roundoff < .5 * area) previousStretched++;
                assertTrue(uvArea(after) * span * span + roundoff >= .54 * area, model);
                for (int i = 0; i < 3; i++) {
                    int j = (i + 1) % 3;
                    int p = refs.get(i).positionIndex(), q = refs.get(j).positionIndex();
                    if (difference(positions.get(p), positions.get(q)).length() < .05) continue;
                    long key = ((long) Math.min(p, q) << 32) | Math.max(p, q);
                    var edge = new Edge(before, after, p < q ? i : j, p < q ? j : i);
                    var other = edges.put(key, edge);
                    if (other == null || !edge.smooth(other)) continue;
                    checked++;
                    if (edge.jump(other, false, layout.sourceColumns())) previousJumps++;
                    if (edge.jump(other, true, layout.sourceColumns())) jumps++;
                }
            }
            assertTrue(triangles > 3000, model);
            assertEquals(0, jumps, model);
        }
        assertTrue(checked > 9000);
        assertTrue(previousJumps >= 250, "Exercise the old projection cuts");
        assertTrue(previousStretched > 1000, "Exercise the old surfaces with pixel aspect over 2:1");
    }

    private static Vector3d difference(ObjMeshData.Vec3 a, ObjMeshData.Vec3 b) {
        return new Vector3d(a.x() - b.x(), a.y() - b.y(), a.z() - b.z());
    }

    private static double uvArea(MeshTestResources.MappedFace face) {
        float[] u = face.u(), v = face.v();
        return Math.abs((u[1] - u[0]) * (v[2] - v[0]) - (u[2] - u[0]) * (v[1] - v[0]));
    }

    private record Edge(MeshTestResources.MappedFace before, MeshTestResources.MappedFace after, int a, int b) {
        boolean smooth(Edge other) {
            var n = after.normal();
            var m = other.after.normal();
            return n.x() * m.x() + n.y() * m.y() + n.z() * m.z() >= Math.cos(Math.toRadians(5));
        }

        boolean jump(Edge other, boolean current, int tiles) {
            var first = current ? after : before;
            var second = current ? other.after : other.before;
            return distance(first, a, second, other.a, tiles) >= .25 || distance(first, b, second, other.b, tiles) >= .25;
        }

        private static double distance(MeshTestResources.MappedFace x, int i, MeshTestResources.MappedFace y, int j, int tiles) {
            return Math.hypot(Math.IEEEremainder((x.u()[i] - y.u()[j]) * tiles, 6),
                    Math.IEEEremainder((x.v()[i] - y.v()[j]) * tiles, 6));
        }
    }
}
