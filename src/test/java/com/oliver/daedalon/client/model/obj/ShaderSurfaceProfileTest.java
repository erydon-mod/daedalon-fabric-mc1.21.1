package com.oliver.daedalon.client.model.obj;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ShaderSurfaceProfileTest {
    private static final String VERTEX = """
            // Complementary Shaders by EminGT
            flat out int mat;
            mat = int(mc_Entity.x + 0.5);
            """;
    private static final String WATER = """
            // Complementary Shaders by EminGT
            flat in int mat;
            bool translucentMultCalculated = false;
            if (mat == 32000) { // Water
               // Step 2: Water Normals
               shade();
            }
            """;
    private static final Set<String> ROOTS = Set.of("/day", "/night");
    private static final Map<Integer, String> IDS = Map.of(32000, "water", 10049, "water_cauldron", 10721, "ladder");

    private static Map<String, String> stages() {
        Map<String, String> stages = new HashMap<>();
        for (String root : ROOTS) {
            stages.put(root + "/gbuffers_water.vsh", VERTEX);
            stages.put(root + "/gbuffers_water.fsh", WATER);
            stages.put(root + "/shadow.vsh", VERTEX + "if (mat == 32000) { // Water\n}");
            stages.put(root + "/shadow.fsh", WATER);
        }
        return stages;
    }

    private static ShaderSurfaceProfile inspect(Map<String, String> stages, int occupied) {
        return ShaderSurfaceProfile.inspect(ROOTS, stages::get, id -> occupied == id,
                (id, name) -> name.equals(IDS.get(id)));
    }

    @Test
    void rejectSharedVocabularyWithAGeometryWriterOrVoxelLighting() {
        var sources = stages();
        assertTrue(inspect(sources, 0).stationaryWater());
        sources.put("/night/shadow.gsh", "void main() {}");
        assertEquals(ShaderSurfaceProfile.NATIVE, inspect(sources, 0));
        String voxel = WATER + "vec3 voxelBlockLighting;";
        assertSame(voxel, ComplementaryBasinWater.adaptFragment("gbuffers_water", voxel));
        sources.remove("/night/shadow.gsh");
        sources.put("/day/gbuffers_water.fsh", voxel);
        assertFalse(inspect(sources, 0).stationaryWater());
        assertTrue(inspect(stages(), 0).stationaryWater());
    }

    @Test
    void reservationsAndMissingMappingsRejectOnlyDependentRoutes() {
        var stages = stages();
        assertEquals(new ShaderSurfaceProfile(32001, false), inspect(stages, 5000));
        assertEquals(new ShaderSurfaceProfile(0, true), inspect(stages, 32001));
        assertEquals(new ShaderSurfaceProfile(0, true),
                ShaderSurfaceProfile.inspect(ROOTS, stages::get, id -> false, (id, key) -> id != 10049 && key.equals(IDS.get(id))));
        assertEquals(ShaderSurfaceProfile.NATIVE,
                ShaderSurfaceProfile.inspect(ROOTS, stages::get, id -> false, (id, key) -> id != 32000 && key.equals(IDS.get(id))));
        assertEquals(ShaderSurfaceProfile.NATIVE,
                ShaderSurfaceProfile.inspect(ROOTS, stages::get, id -> false, (id, key) -> true));
        assertEquals(ShaderSurfaceProfile.NATIVE, ShaderSurfaceProfile.of(null));
        assertEquals(ShaderSurfaceProfile.NATIVE, ShaderSurfaceProfile.of(new Object()));
    }

    @Test
    void editedAndPartialProgramsCannotPublishAnAlias() {
        for (String file : stages().keySet()) {
            var stages = stages();
            stages.remove(file);
            assertFalse(inspect(stages, 0).stationaryWater(), file);
            if (file.contains("shadow")) assertFalse(inspect(stages, 0).nonSolidPanels(), file);
        }
        var stages = stages();
        for (String extension : Set.of(".gsh", ".tcs", ".tes")) {
            String extra = "/day/shadow" + extension;
            stages.put(extra, "void main() {}");
            assertEquals(ShaderSurfaceProfile.NATIVE, inspect(stages, 0));
            stages.remove(extra);
            extra = "/night/gbuffers_water" + extension;
            stages.put(extra, "void main() {}");
            assertEquals(new ShaderSurfaceProfile(0, true), inspect(stages, 0));
            stages.remove(extra);
        }
        for (String write : Set.of("mat = 0;", "mat += 1;", "++mat;", "mat--;")) {
            stages.put("/day/gbuffers_water.vsh", VERTEX + write);
            assertFalse(inspect(stages, 0).stationaryWater(), write);
        }
        stages.put("/day/gbuffers_water.vsh", VERTEX + VERTEX);
        assertFalse(inspect(stages, 0).stationaryWater());
        stages.put("/day/gbuffers_water.vsh", VERTEX);
        stages.put("/day/gbuffers_water.fsh", WATER + WATER);
        assertFalse(inspect(stages, 0).stationaryWater());
        String nativeRange = WATER.replace("mat == 32000", "mat < 32004") + "if (mat < 32000) {}";
        stages.put("/day/gbuffers_water.fsh", nativeRange);
        assertTrue(inspect(stages, 0).stationaryWater());
        assertSame(nativeRange, ComplementaryBasinWater.adaptFragment("gbuffers_water", nativeRange));
    }
}
