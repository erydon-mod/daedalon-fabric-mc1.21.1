package com.oliver.daedalon.client.compat.packed;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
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
    @ResourceLock(Resources.SYSTEM_PROPERTIES)
    void compactDrawVetoIsReadOnceBeforeAnyGlCall() throws Exception {
        String key = "daedalon.disable.compactTriangles";
        String previous = System.setProperty(key, "true");
        URL main = TerrainProgram.class.getProtectionDomain().getCodeSource().getLocation();
        // No LWJGL classes in this loader. Even the first GL query would fail.
        try (var isolated = new URLClassLoader(new URL[]{main}, ClassLoader.getPlatformClassLoader())) {
            Class<?> target = Class.forName(TerrainProgram.class.getName(), true, isolated);
            var permits = target.getMethod("permits", boolean.class);
            assertEquals(false, permits.invoke(null, false));
            System.clearProperty(key);
            assertEquals(false, permits.invoke(null, true));
        } finally {
            if (previous == null) System.clearProperty(key);
            else System.setProperty(key, previous);
        }
    }

    @Test
    void jvmOverrideWorksWithoutFabric() {
        assertTrue(experimentalTerrainEnabled("true", () -> fail("unnecessary config access")));
        assertFalse(experimentalTerrainEnabled(null, () -> { throw new IllegalStateException(); }));
        assertFalse(experimentalTerrainEnabled(null, () -> { throw new NoClassDefFoundError(); }));
    }
}
