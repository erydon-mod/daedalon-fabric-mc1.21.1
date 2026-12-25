package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.UrnBlock;
import net.minecraft.util.Identifier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.*;

final class UrnBodyProjectionTest {
    @ParameterizedTest
    @CsvSource({"amphora,1.5", "lekythos,2", "kylix,4.1", "diota,2.4",
            "kalyx,3", "pelike,0", "pithos,0", "stamnos,0", "rhabdos,2", "salpinx,1.6"})
    void packagedVesselKeepsDistortionWithinItsMeasuredAreaBudget(String style, double maxPercent) throws Exception {
        var resources = MeshTestResources.packaged();
        var definition = ObjMeshDefinition.load(resources, new Identifier("daedalon", "models/mesh/urn_" + style + ".json"));
        assertTrue(definition.forceUvProjection());
        var mesh = ObjMeshParser.parse(resources, definition);
        var p = MeshTestResources.transformed(definition, mesh);
        var layout = WorldTexturePhase.urnSurface();
        var mapper = new MeshTestResources.FaceMapper(definition, mesh, p, layout);
        double area = 0, stretched = 0;
        for (var face : mesh.faces()) {
            if (!face.material().equals("none")) continue;  // Diota's separate bronze handle map
            var vertices = face.vertices();
            assertEquals(3, vertices.size());
            var mapped = mapper.read(face);
            if (mapped == null) continue;
            assertTrue(mapped.projected());
            float[] u = mapped.u(), v = mapped.v();
            for (var size : UrnBlock.UrnSize.values()) {
                for (int i = 0; i < 3; i++) {
                    assertTrue(layout.mapU(u[i] * size.scale(), 0) >= 0);
                    assertTrue(layout.mapU(u[i] * size.scale(), layout.phaseCount() - 1) <= 1);
                    assertTrue(layout.mapV(v[i] * size.scale()) >= 0 && layout.mapV(v[i] * size.scale()) <= 1);
                }
            }
            var a = p.get(vertices.get(0).positionIndex());
            var b = p.get(vertices.get(1).positionIndex());
            var c = p.get(vertices.get(2).positionIndex());
            double xx = squaredDistance(a, b), yy = squaredDistance(a, c);
            double xy = (xx + yy - squaredDistance(b, c)) / 2;
            double det = xx * yy - xy * xy;
            if (det <= 1e-24) continue;
            double surface = .5 * Math.sqrt(det);
            // Use the physical 4-by-1 material window. Size transforms scale UVs and geometry together.
            double us = 4.0 * (u[1] - u[0]), ut = 4.0 * (u[2] - u[0]);
            double vs = v[1] - v[0], vt = v[2] - v[0];
            double trace = (yy * (us * us + vs * vs) + xx * (ut * ut + vt * vt)
                    - 2 * xy * (us * ut + vs * vt)) / det;
            double jacobian = Math.abs(us * vt - ut * vs) / Math.sqrt(det);
            area += surface;
            // trace / Jacobian = principal stretch ratio + its reciprocal.
            if (trace > (4 + .25) * jacobian) stretched += surface;
        }
        assertTrue(area > 1, "Expected the entire packaged body");
        double percent = 100 * stretched / area;
        assertTrue(percent <= maxPercent, () -> style + " has " + percent + "% of its body stretched above 4x");
    }

    private static double squaredDistance(ObjMeshData.Vec3 a, ObjMeshData.Vec3 b) {
        double x = (double) a.x() - b.x(), y = (double) a.y() - b.y(), z = (double) a.z() - b.z();
        return x * x + y * y + z * z;
    }
}
