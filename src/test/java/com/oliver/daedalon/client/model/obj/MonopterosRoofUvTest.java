package com.oliver.daedalon.client.model.obj;

import com.google.gson.JsonParser;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

final class MonopterosRoofUvTest {
    private record Edge(int start, int end, MeshTestResources.MappedFace previous, MeshTestResources.MappedFace current) { }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void outerRoofLosesSmoothSeamsAndRetainsItsPhysicalGrainScale(boolean packaged) throws Exception {
        var resources = packaged ? MeshTestResources.packaged() : MeshTestResources.reference();
        var layout = WorldTexturePhase.detailedSurface();
        for (int diameter : List.of(4, 6, 8)) {
            var id = new Identifier("daedalon", "models/mesh/monopteros_" + diameter + "m.json");
            var definition = ObjMeshDefinition.load(resources, id);
            assertEquals(ObjMeshDefinition.UvProjection.MONOPTEROS_ROOF, definition.uvProjection());
            var mesh = ObjMeshParser.parse(resources, definition);
            var p = MeshTestResources.transformed(definition, mesh);
            var bounds = ObjMeshData.Bounds.of(p);
            var original = new MeshTestResources.FaceMapper(legacyDefinition(resources, id), mesh, p, layout);
            var current = new MeshTestResources.FaceMapper(definition, mesh, p, layout);
            var edges = new HashMap<Long,List<Edge>>();
            int changed = 0;
            for (var face : mesh.faces()) {
                var old = original.read(face);
                var now = current.read(face);
                if (old == null) continue;
                boolean different = false;
                float cy = 0, cx = 0, cz = 0;
                var refs = face.vertices();
                for (int i = 0; i < refs.size(); i++) {
                    var pt = p.get(refs.get(i).positionIndex());
                    cy += pt.y(); cx += pt.x() - .5F; cz += pt.z() - .5F;
                    different |= Math.abs(now.u()[i] - old.u()[i]) > 1e-6 || Math.abs(now.v()[i] - old.v()[i]) > 1e-6;
                    assertTrue(layout.mapU(now.u()[i], 0) >= 0 && layout.mapU(now.u()[i], 5) <= 1);
                    assertTrue(layout.mapV(now.v()[i]) >= 0 && layout.mapV(now.v()[i]) <= 1);
                    int j = (i + 1) % refs.size();
                    int a = refs.get(i).positionIndex(), b = refs.get(j).positionIndex();
                    long key = ((long)Math.min(a,b) << 32) | Math.max(a,b);
                    edges.computeIfAbsent(key, unused -> new ArrayList<>(2))
                            .add(new Edge(a < b ? i : j, a < b ? j : i, old, now));
                }
                if (!different) continue;
                changed++;
                assertTrue(cy / refs.size() >= .34 * bounds.spanY(), "Protected lower fascia");
                assertTrue(Math.hypot(cx, cz) / refs.size() < .895 * diameter / 2, "Protected outer eave");
                assertTrue(now.normal().y() >= 0, "Protected underside");
                for (int i = 0; i < refs.size(); i++) {
                    var pt = p.get(refs.get(i).positionIndex());
                    double radial = 1.10 / Math.sqrt(1 + (pt.y() / bounds.spanY() - .35) / .68);
                    assertEquals((.5 - bounds.minX() + (pt.x() - .5) * radial) / 8, now.u()[i], 1e-6);
                    assertEquals((.5 - bounds.minZ() + (pt.z() - .5) * radial) / 8, now.v()[i], 1e-6);
                }
            }
            assertTrue(changed > 1500);
            int resolved = 0;
            for (var pair : edges.values()) {
                if (pair.size() != 2) continue;
                var a = pair.get(0); var b = pair.get(1);
                var na = a.current.normal(); var nb = b.current.normal();
                if (na.x() * nb.x() + na.y() * nb.y() + na.z() * nb.z() < Math.cos(Math.toRadians(5))) continue;
                double oldGap = gap(a, b, a.previous, b.previous);
                double newGap = gap(a, b, a.current, b.current);
                assertFalse(oldGap <= .01 && newGap > .01, "New smooth-edge gap on " + id);
                if (oldGap >= 4 && newGap <= .01) resolved++;
            }
            assertTrue(resolved >= 100, "Expected to close the old roof chart boundaries on " + id);
        }
    }

    private static double gap(Edge a, Edge b, MeshTestResources.MappedFace u, MeshTestResources.MappedFace v) {
        double worst = 0;
        for (double t : new double[]{0, .25, .5, .75, 1}) {
            for (int axis = 0; axis < 2; axis++) {
                float[] x = axis == 0 ? u.u() : u.v(), y = axis == 0 ? v.u() : v.v();
                double diff = (1-t) * (x[a.start] - y[b.start]) + t * (x[a.end] - y[b.end]);
                worst = Math.max(worst, Math.abs(diff - Math.rint(diff)) * 96);
            }
        }
        return worst;
    }

    private static ObjMeshDefinition legacyDefinition(ResourceManager resources, Identifier id) throws Exception {
        var source = resources.getResource(id).orElseThrow();
        try (var reader = source.getReader()) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            json.addProperty("uv_projection", "axis_stabilized_box");
            var bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            var resource = new Resource(source.getPack(), () -> new ByteArrayInputStream(bytes));
            var manager = (ResourceManager) Proxy.newProxyInstance(ResourceManager.class.getClassLoader(),
                    new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                        assertEquals("getResource", method.getName());
                        assertEquals(id, args[0]);
                        return Optional.of(resource);
                    });
            return ObjMeshDefinition.load(manager, id);
        }
    }
}
