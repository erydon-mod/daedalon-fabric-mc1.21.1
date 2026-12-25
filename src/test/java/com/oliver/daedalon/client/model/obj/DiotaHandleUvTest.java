package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.UrnBlock;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class DiotaHandleUvTest {
    @Test void shippedHandlesStayInsideTheirSpriteAtEverySizeAndSheetPhase() throws Exception {
        var resources = MeshTestResources.packaged();
        var def = ObjMeshDefinition.load(resources, new Identifier("daedalon", "models/mesh/urn_diota.json"));
        var mesh = ObjMeshParser.parse(resources, def);
        assertEquals(DiotaHandleUv.TEXTURE, mesh.materialTextures().get("bronze_handles"));
        var layout = WorldTexturePhase.urnSurface();
        var mapper = new MeshTestResources.FaceMapper(def, mesh, MeshTestResources.transformed(def, mesh), layout);
        for (String stone : List.of("statue_spartan_promachos_aterzon", "statue_spartan_promachos_aterzon_aged")) {
            assertEquals(1, DiotaHandleUv.tag(List.of(new Identifier("daedalon", "block/" + stone), DiotaHandleUv.TEXTURE)));
        }
        for (String metal : List.of("bronze", "silver")) {
            var wholeMetal = new Identifier("daedalon", "block/" + metal);
            assertEquals(-1, DiotaHandleUv.tag(List.of(wholeMetal, wholeMetal)));
        }

        int formerlyOutside = 0;
        for (var face : mesh.faces()) {
            if (!face.material().equals("bronze_handles")) continue;
            var mapped = mapper.read(face);
            for (var size : UrnBlock.UrnSize.values()) {
                for (int i = 0; i < mapped.u().length; i++) {
                    float u = mapped.u()[i] * size.scale(), v = mapped.v()[i] * size.scale();
                    if (u > 1 || v > 1) formerlyOutside++;
                    for (int pixels : new int[]{16, 32, 64}) {
                        float lo = .5F / pixels, hi = 1 - lo;
                        float fixedU = DiotaHandleUv.sample(u, pixels), fixedV = DiotaHandleUv.sample(v, pixels);
                        assertTrue(fixedU >= lo && fixedU <= hi && fixedV >= lo && fixedV <= hi);
                        assertEquals((mapped.u()[i] / UrnBlock.UrnSize.LARGE.scale()) * (hi-lo),
                                (fixedU-lo)/size.scale(), 1e-6);
                    }
                    for (int phase = 0; phase < layout.phaseCount(); phase++) {
                        float metalU = layout.mapU(u, phase), metalV = layout.mapV(v);
                        assertTrue(metalU >= 0 && metalU <= 1 && metalV >= 0 && metalV <= 1);
                    }
                }
            }
        }
        assertTrue(formerlyOutside > 0, "The real large handles must exercise the original overrun");
    }
}
