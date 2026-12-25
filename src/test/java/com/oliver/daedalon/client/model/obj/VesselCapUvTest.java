package com.oliver.daedalon.client.model.obj;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class VesselCapUvTest {
    @Test void flatCapsUseTheSamePixelSizeInBothDirectionsOnEveryShippedVessel() throws Exception {
        var resources = MeshTestResources.packaged();
        int models = 0;
        try (var files = Files.list(Path.of("src/main/resources/assets/daedalon/models/mesh"))) {
            for (var path : files.filter(p -> p.getFileName().toString().matches("(finial_.*|urn_.*|fountain_pege)\\.json")).toList()) {
                String name = path.getFileName().toString();
                var definition = ObjMeshDefinition.load(resources, new Identifier("daedalon","models/mesh/" + name));
                var data = ObjMeshParser.parse(resources, definition);
                var layout = name.startsWith("urn_") ? WorldTexturePhase.urnSurface() : WorldTexturePhase.detailedSurface();
                var positions = MeshTestResources.transformed(definition, data);
                var span = ObjMeshData.Bounds.of(positions).largestSpan();
                var mapper = new MeshTestResources.FaceMapper(definition, data, positions, layout);
                int caps = 0;
                for (var face : data.faces()) {
                    if (!face.material().equals("none")) continue;
                    var refs = face.vertices();
                    var mapped = mapper.read(face);
                    if (mapped == null || !mapped.projected() || Math.abs(mapped.normal().y()) < .9999) continue;
                    float[] u = mapped.u(), v = mapped.v();
                    var first = positions.get(refs.get(0).positionIndex());
                    for (int i = 1; i < refs.size(); i++) {
                        var point = positions.get(refs.get(i).positionIndex());
                        // Convert both atlas axes back to tile units. Normalised U and V
                        // have different physical widths on a 12-by-6 tile sprite.
                        double tilesU = (layout.mapU(u[i],5)-layout.mapU(u[0],5))*12;
                        double tilesV = (layout.mapV(v[i])-layout.mapV(v[0]))*6;
                        double tilesPerMetre = layout.sourceRows()/Math.max(span, definition.boxProjectionSpan());
                        assertEquals(Math.abs(point.x()-first.x())*tilesPerMetre, Math.abs(tilesU), 2e-5, name);
                        assertEquals(Math.abs(point.z()-first.z())*tilesPerMetre, Math.abs(tilesV), 2e-5, name);
                        assertTrue(layout.mapU(u[i],0)>=-1e-6 && layout.mapU(u[i],5)<=1+1e-6, name);
                        assertTrue(layout.mapV(v[i])>=-1e-6 && layout.mapV(v[i])<=1+1e-6, name);
                    }
                    caps++;
                }
                assertTrue(caps > 0, name);
                models++;
            }
        }
        assertEquals(17, models);
    }
}
