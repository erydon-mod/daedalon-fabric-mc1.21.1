package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.LanternBlock;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class LanternSurfaceProjectionTest {
    private static final BlockPos ORIGIN = new BlockPos(-7, 83, 11);
    private static final double MIN_SCALE = Math.cos(Math.toRadians(15));
    private static final double EPSILON = 3e-7;

    @Test void cardinalFacesKeepWorldPhaseAtBothSizesAndEveryRotation() {
        var point = new ObjMeshData.Vec3(.24F, .31F, .81F);
        float[] u = new float[1], v = new float[1];
        for (var mount : LanternBlock.Mount.values()) for (var size : LanternBlock.Size.values()) {
            for (Direction facing : Direction.Type.HORIZONTAL) for (Direction axis : Direction.values()) {
                var pose = LanternMeshTransform.forMount(mount, size, facing);
                var chart = new LanternUvCharts.Chart(axis, axis.getOffsetX(), axis.getOffsetY(), axis.getOffsetZ(), 0);
                chart.project(point, u, v, 0);
                Direction face = pose.rotateFace(axis);
                double x = pose.x(point.x(), point.z()), y = pose.y(point.y()), z = pose.z(point.x(), point.z());
                double cx = pose.x(.5F,.5F), cy = pose.y(.5F), cz = pose.z(.5F,.5F);
                assertEquals(LanternWorldUv.s(face, ORIGIN, x, z),
                        LanternWorldUv.s(face, ORIGIN, cx, cz) + pose.surfaceS(face, u[0], v[0]), EPSILON);
                assertEquals(LanternWorldUv.t(face, ORIGIN, y, z),
                        LanternWorldUv.t(face, ORIGIN, cy, cz) + pose.surfaceT(face, u[0], v[0]), EPSILON);
            }
        }
    }

    @Test void packagedAndSourceTrianglesRetainScaleAndWindingInEveryPose() throws Exception {
        for (var resources : List.of(MeshTestResources.packaged(), MeshTestResources.reference())) {
            Set<String> groups = new HashSet<>();
            for (String model : List.of("georgian", "gothic", "byzantine", "suspension")) {
                var id = new Identifier("daedalon", "models/mesh/lantern_" + model + ".json");
                var definition = ObjMeshDefinition.load(resources, id);
                var mesh = ObjMeshParser.parse(resources, definition);
                var positions = MeshTestResources.transformed(definition, mesh);
                var charts = LanternUvCharts.bake(mesh, positions);
                var edges = new Long2IntOpenHashMap();
                edges.defaultReturnValue(-1);
                var normals = new Vector3d[charts.length];
                var u = new float[3]; var v = new float[3];
                var s = new double[3]; var t = new double[3];
                var p = new Vector3d[]{new Vector3d(), new Vector3d(), new Vector3d()};
                int checked = 0;
                double worst = 1;
                for (int i = 0; i < mesh.faces().size(); i++) {
                    var face = mesh.faces().get(i);
                    var chart = charts[i];
                    if (face.material().equals("glass") || face.material().equals("flame")) {
                        assertNull(chart);
                        continue;
                    }
                    assertNotNull(chart);
                    var tag = ShaderTerrainNormalBridge.lanternSurfaceTag(3, chart.face(), false);
                    assertEquals(chart.face(), ShaderTerrainNormalBridge.lanternProjection(tag));
                    assertEquals(3, ShaderTerrainNormalBridge.decodeObjMaterialTag(tag));
                    groups.add(model + "/" + face.objectName());
                    for (int j = 0; j < 3; j++) {
                        var vertex = positions.get(face.vertices().get(j).positionIndex());
                        chart.project(vertex, u, v, j);
                        assertTrue(u[j] >= 0 && u[j] <= 1 && v[j] >= 0 && v[j] <= 1, "Display sprite bounds");
                        p[j].set(vertex.x(), vertex.y(), vertex.z());
                    }
                    var ab = p[1].sub(p[0]);
                    var ac = p[2].sub(p[0]);
                    double longest = Math.max(ab.distance(ac), Math.max(ab.length(), ac.length()));
                    var normal = ab.cross(ac);
                    double area = normal.length();
                    if (area == 0) continue; // A few tiny source bevels collapse at float precision.
                    double cosine = normal.dot(chart.nx(), chart.ny(), chart.nz()) / area;
                    assertTrue(cosine >= MIN_SCALE - 1e-6, () -> model + "/" + face.objectName() + " cosine " + cosine);
                    worst = Math.max(worst, 1 / cosine);
                    if (face.material().equals("stone") && longest >= .04) {
                        normals[i] = new Vector3d(normal).div(area);
                        // A five-centimetre join on Large exposed a North/Up split on a single
                        // Georgian moulding. Check both ends share exactly one basis and origin.
                        for (int j = 0; j < 3; j++) {
                            int a = face.vertices().get(j).positionIndex();
                            int b = face.vertices().get((j + 1) % 3).positionIndex();
                            var va = positions.get(a); var vb = positions.get(b);
                            if (Vector3d.distance(va.x(),va.y(),va.z(),vb.x(),vb.y(),vb.z()) < .04) continue;
                            int other = edges.put(((long) Math.min(a,b) << 32) | Math.max(a,b), i);
                            if (other >= 0 && normals[i].dot(normals[other]) > Math.cos(Math.toRadians(.1))) {
                                assertEquals(chart, charts[other], model + "/" + face.objectName());
                            }
                        }
                    }
                    for (var size : LanternBlock.Size.values()) for (Direction facing : Direction.Type.HORIZONTAL) {
                        boolean hardware = model.equals("suspension");
                        var pose = pose(face.objectName(), size, facing);
                        var axis = pose.rotateFace(chart.face());
                        for (int j = 0; j < 3; j++) {
                            s[j] = pose.surfaceS(axis, u[j], v[j]);
                            t[j] = pose.surfaceT(axis, u[j], v[j]);
                        }
                        double mapped = (s[1]-s[0]) * (t[2]-t[0]) - (s[2]-s[0]) * (t[1]-t[0]);
                        double scale = hardware ? 1 : size.metres;
                        // Signed projected area includes the physical size, surface tilt and Minecraft's V direction.
                        assertEquals(-area * cosine * scale * scale, mapped, EPSILON * longest * scale * scale);
                        checked++;
                    }
                }
                assertTrue(checked > 100_000, "Exercise every component of " + model);
                System.out.printf("%s: %d posed triangles, worst chart stretch %.6f%n", model, checked, worst);
            }
            for (String model : List.of("georgian", "gothic", "byzantine")) {
                for (String mount : List.of("pier", "wall", "hanging")) {
                    for (String role : List.of("stone", "lead", "bronze")) {
                        assertTrue(groups.contains(model + "/" + mount + "_" + role));
                    }
                }
            }
            for (String name : List.of("half_chain", "full_chain", "canopy")) {
                assertTrue(groups.contains("suspension/" + name));
                assertTrue(groups.contains("suspension/" + name + "_small"));
            }
        }
    }

    private static LanternMeshTransform pose(String group, LanternBlock.Size size, Direction facing) {
        if (group.startsWith("half_chain")) return LanternMeshTransform.HALF_CHAIN;
        if (group.startsWith("full_chain")) return LanternMeshTransform.FULL_CHAIN;
        if (group.startsWith("canopy")) return LanternMeshTransform.CANOPY;
        var mount = group.startsWith("pier_") ? LanternBlock.Mount.PIER
                : group.startsWith("wall_") ? LanternBlock.Mount.WALL : LanternBlock.Mount.HANGING;
        return LanternMeshTransform.forMount(mount, size, facing);
    }
}
