package com.oliver.daedalon.client.model.obj;

import net.minecraft.util.Identifier;
import org.joml.Intersectiond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.BitSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class LanternStoneLightingTest {
    @Test void onlyStoneBeyondTheChamberIsShielded() throws Exception {
        var resources = MeshTestResources.packaged();
        for (String style : List.of("georgian", "gothic", "byzantine", "suspension")) {
            var id = new Identifier("daedalon", "models/mesh/lantern_" + style + ".json");
            var data = ObjMeshParser.parse(resources, ObjMeshDefinition.load(resources, id));
            var exterior = LanternStoneLighting.exterior(data);
            for (int i = exterior.nextSetBit(0); i >= 0; i = exterior.nextSetBit(i + 1)) {
                var face = data.faces().get(i);
                assertEquals("stone", face.material());
                assertTrue(face.objectName().equals("pier_stone") || face.objectName().equals("hanging_stone"));
            }
            if (style.equals("suspension")) continue;
            for (String mount : List.of("pier_stone", "hanging_stone")) {
                var origin = new Vector3d(0, style.equals("georgian") && mount.equals("pier_stone") ? .383 : .46, 0);
                // Slight offsets avoid shared edges. Gothic jambs sit 30 degrees around from Georgian.
                var jamb = style.equals("gothic") ? new Vector3d(.86, 0, .50) : new Vector3d(1, 0, .01);
                checkLayers(data, exterior, mount, origin, jamb);
                checkLayers(data, exterior, mount, origin, new Vector3d(.01, 1, .02));
                checkLayers(data, exterior, mount, origin, new Vector3d(.01, -1, .02));
            }
        }
    }

    // Trace an independent probe through each assembly. The second floor or roof layer
    // often also faces the flame, so a normals-only test would light both layers.
    private static void checkLayers(ObjMeshData data, BitSet exterior, String mount, Vector3d origin, Vector3d ray) {
        int first = -1, second = -1;
        double nearest = Double.POSITIVE_INFINITY, next = Double.POSITIVE_INFINITY;
        for (int i = 0; i < data.faces().size(); i++) {
            var face = data.faces().get(i);
            if (!face.objectName().equals(mount)) continue;
            var v = face.vertices();
            var a = data.positions().get(v.get(0).positionIndex());
            var b = data.positions().get(v.get(1).positionIndex());
            var c = data.positions().get(v.get(2).positionIndex());
            double hit = Intersectiond.intersectRayTriangle(origin.x, origin.y, origin.z, ray.x, ray.y, ray.z,
                    a.x(), a.y(), a.z(), b.x(), b.y(), b.z(), c.x(), c.y(), c.z(), 1e-14);
            if (hit <= 0) continue;
            if (hit < nearest) {
                second = first;
                next = nearest;
                first = i;
                nearest = hit;
            } else if (hit < next) {
                second = i;
                next = hit;
            }
        }
        String label = data.objId() + "/" + mount + " ray " + ray;
        assertTrue(first >= 0 && second >= 0, label);
        assertFalse(exterior.get(first), "Exposed stone should receive flame light " + label);
        assertTrue(exterior.get(second), "Light must stop at the first stone layer " + label);
    }
}
