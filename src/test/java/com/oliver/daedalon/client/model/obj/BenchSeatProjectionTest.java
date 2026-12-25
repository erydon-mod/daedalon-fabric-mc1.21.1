package com.oliver.daedalon.client.model.obj;

import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BenchSeatProjectionTest {
    @ParameterizedTest
    @CsvSource({"exedra, 0.45, 0.55, false", "exedra, 0.45, 0.55, true",
            "hedra, 0.52, 0.61, false", "hedra, 0.52, 0.61, true"})
    void seatGrainIsContinuousAtEveryWidthAndOnTheHeldItem(String model, float seatBase, float seatTop,
                                                           boolean packaged) throws Exception {
        var resources = packaged ? MeshTestResources.packaged() : MeshTestResources.reference();
        for (String size : List.of("2m", "3m", "4m", "item")) {
            var id = new Identifier("daedalon", "models/mesh/" + model + "_" + size + ".json");
            var definition = ObjMeshDefinition.load(resources, id);
            if (packaged) {
                var expected = Path.of("src/main/optimized-meshes", model + "_" + size + ".obj");
                try (var input = resources.getResource(definition.objId()).orElseThrow().getInputStream()) {
                    assertTrue(Arrays.equals(Files.readAllBytes(expected), input.readAllBytes()),
                            id + " must use the reviewed render mesh in the packaged regression");
                }
            }
            var mesh = ObjMeshParser.parse(resources, definition);
            var positions = MeshTestResources.transformed(definition, mesh);
            var bounds = ObjMeshData.Bounds.of(positions);
            var mapper = new MeshTestResources.FaceMapper(definition, mesh, positions, WorldTexturePhase.detailedSurface());
            int tiltedSeatFaces = 0;
            for (var face : mesh.faces()) {
                var refs = face.vertices();
                var mapped = mapper.read(face);
                if (mapped == null) continue;
                var normal = mapped.normal();
                var nominal = mapped.nominal();
                float height = 0;
                for (var ref : refs) height += positions.get(ref.positionIndex()).y();
                height /= refs.size();
                if (height < seatBase || height > seatTop || nominal != Direction.UP) continue;
                if (normal.y() < .93F) tiltedSeatFaces++;

                float[] u = mapped.u(), v = mapped.v();
                for (int i = 0; i < refs.size(); i++) {
                    var p = positions.get(refs.get(i).positionIndex());
                    // A single X/Z field across the seat at the four-metre material span.
                    // This also checks orientation, density and agreement at shared corners.
                    assertEquals((p.x() - bounds.minX()) / 4F, u[i], 1e-6, size);
                    assertEquals((p.z() - bounds.minZ()) / 4F, v[i], 1e-6, size);
                }
            }
            assertTrue(tiltedSeatFaces >= 5, size + " must exercise the sloping seat edges");
        }
    }
}
