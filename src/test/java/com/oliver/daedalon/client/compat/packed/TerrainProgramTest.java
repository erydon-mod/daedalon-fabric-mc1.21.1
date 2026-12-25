package com.oliver.daedalon.client.compat.packed;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.oliver.daedalon.client.compat.packed.TerrainProgram.experimentalTerrainEnabled;
import static org.junit.jupiter.api.Assertions.*;

class TerrainProgramTest {
    @Test
    void instanceSettingRequiresAnExplicitTrue(@TempDir Path config) throws IOException {
        Path file = config.resolve("erydon-complementary.properties");
        assertFalse(experimentalTerrainEnabled(null, () -> config));
        Files.writeString(file, "experimentalTerrain=true\n");
        assertTrue(experimentalTerrainEnabled(null, () -> config));
        assertFalse(experimentalTerrainEnabled("false", () -> config));
        assertFalse(experimentalTerrainEnabled("unknown", () -> config));
        Files.writeString(file, "experimentalTerrain=yes\n");
        assertFalse(experimentalTerrainEnabled(null, () -> config));
        Files.writeString(file, "experimentalTerrain=true\ninvalid=\\uZZZZ\n");
        assertFalse(experimentalTerrainEnabled(null, () -> config));
    }

    @Test
    void jvmOverrideWorksWithoutFabric() {
        assertTrue(experimentalTerrainEnabled("true", () -> fail("unnecessary config access")));
        assertFalse(experimentalTerrainEnabled(null, () -> { throw new IllegalStateException(); }));
        assertFalse(experimentalTerrainEnabled(null, () -> { throw new NoClassDefFoundError(); }));
    }
}
