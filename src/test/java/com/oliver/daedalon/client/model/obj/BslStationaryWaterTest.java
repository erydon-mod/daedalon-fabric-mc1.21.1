package com.oliver.daedalon.client.model.obj;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.irisshaders.iris.helpers.StringPair;
import net.irisshaders.iris.shaderpack.include.AbsolutePackPath;
import net.irisshaders.iris.shaderpack.include.FileNode;
import net.irisshaders.iris.shaderpack.include.IncludeGraph;
import net.irisshaders.iris.shaderpack.include.IncludeProcessor;
import net.irisshaders.iris.shaderpack.option.ShaderPackOptions;
import net.irisshaders.iris.shaderpack.preprocessor.JcppProcessor;
import net.irisshaders.iris.shaderpack.preprocessor.PropertiesPreprocessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class BslStationaryWaterTest {
    private static final String SHA512 = "006d309d1283ba95da1f8b6f85f882c8558e33c44f32b625b4e68a0002179b76"
            + "d99181716d20081239e221f78e66787c395828abc81b0f28080e89895db8b277";
    private static final Set<String> ROOTS = Set.of("/world0", "/world-1", "/world1");

    @Test
    void existingIdsAloneNeverAuthorizeTheModdedWaterGroup() {
        var result = ShaderSurfaceProfile.inspect(ROOTS, path -> null, id -> false,
                (id, name) -> id == 20000 || id == 20400);
        assertEquals(20000, result.waterId(20000, 20400));
        var eligible = new ShaderSurfaceProfile(20500, false);
        assertEquals(20500, eligible.waterId(20000, 20400));
        assertEquals(20000, eligible.waterId(20000, -1));
        assertEquals(32000, eligible.waterId(32000, 10049));
        assertEquals(-1, eligible.waterId(-1, -1));
    }

    // Iris 1.8.8's filesystem constructor consults the live client config even for
    // zip files. Resolve the verified archive with its own FileNode parser, then
    // use the same graph constructor as IncludeGraph.map in this headless test.
    private static IncludeGraph loadIncludes(Path root, List<AbsolutePackPath> files) throws Exception {
        var pending = new ArrayDeque<>(files);
        var nodes = new LinkedHashMap<AbsolutePackPath, FileNode>();
        while (!pending.isEmpty()) {
            var path = pending.removeLast();
            if (nodes.containsKey(path)) continue;
            String source = Files.readString(path.resolved(root));
            var node = new FileNode(path, ImmutableList.copyOf(source.split("\\R")));
            nodes.put(path, node);
            pending.addAll(node.getIncludes().values());
        }
        var constructor = IncludeGraph.class.getDeclaredConstructor(ImmutableMap.class, ImmutableMap.class);
        constructor.setAccessible(true);
        return constructor.newInstance(ImmutableMap.copyOf(nodes), ImmutableMap.of());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "DAEDALON_BSL_ZIP", matches = ".+")
    void verifyOfficial10110AcrossDimensions() throws Exception {
        Path zip = Path.of(System.getenv("DAEDALON_BSL_ZIP"));
        assertEquals(SHA512, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512")
                .digest(Files.readAllBytes(zip))), "Expected official BSL 10.1.10 (7va59jcf)");
        try (var fs = FileSystems.newFileSystem(zip)) {
            var root = fs.getPath("/shaders");
            var paths = ImmutableList.<AbsolutePackPath>builder();
            for (String dimension : ROOTS) {
                for (String pass : List.of("/gbuffers_water", "/shadow")) {
                    for (String ext : List.of(".vsh", ".fsh")) {
                        paths.add(AbsolutePackPath.fromAbsolutePath(dimension + pass + ext));
                    }
                }
            }
            var files = paths.build();
            var graph = loadIncludes(root, files);
            // StandardMacros for Iris 1.8.8. The four WorldRenderingPhase ordinals
            // occur in the optional lighting grid. No vendor or GPU feature overrides.
            var environment = List.of(new StringPair("MC_VERSION", "12101"), new StringPair("IS_IRIS", "1"),
                    new StringPair("MC_NORMAL_MAP", "1"), new StringPair("MC_SPECULAR_MAP", "1"),
                    new StringPair("MC_RENDER_STAGE_TERRAIN_SOLID", "8"),
                    new StringPair("MC_RENDER_STAGE_TERRAIN_CUTOUT_MIPPED", "9"),
                    new StringPair("MC_RENDER_STAGE_TERRAIN_CUTOUT", "10"),
                    new StringPair("MC_RENDER_STAGE_TERRAIN_TRANSLUCENT", "17"));
            for (var settings : List.of(Map.<String, String>of(),
                    Map.of("ADVANCED_MATERIALS", "true", "MATERIAL_FORMAT", "1", "PARALLAX", "false"),
                    Map.of("ADVANCED_MATERIALS", "true", "MATERIAL_FORMAT", "1", "PARALLAX", "true"),
                    Map.of("ADVANCED_MATERIALS", "true", "MATERIAL_FORMAT", "1", "MULTICOLORED_BLOCKLIGHT", "true"),
                    Map.of("WAVING_WATER", "false"))) {
                var options = new ShaderPackOptions(graph, settings);
                assertTrue(options.getOptionSet().isBooleanOption("WAVING_WATER"));
                assertTrue(options.getOptionSet().getStringOptions().containsKey("MATERIAL_FORMAT"));
                var parser = new IncludeProcessor(options.getIncludes());
                Map<String, String> resolved = new HashMap<>();
                for (var path : files) {
                    String raw = String.join("\n", parser.getIncludedFile(path)) + "\n";
                    resolved.put(path.getPathString(), JcppProcessor.glslPreprocessSource(raw, environment));
                }
                String block = Files.readString(root.resolve("block.properties"), StandardCharsets.ISO_8859_1);
                var properties = new Properties();
                properties.load(new StringReader(PropertiesPreprocessor.preprocessSource(block, options, environment)));
                BiPredicate<Integer, String> mapped = (id, name) -> Arrays.asList(
                        properties.getProperty("block." + id, "").strip().split("\\s+")).contains("minecraft:" + name);
                var profile = ShaderSurfaceProfile.inspect(ROOTS, resolved::get,
                        id -> properties.containsKey("block." + id), mapped);
                boolean waving = options.getOptionValues().getBooleanValueOrDefault("WAVING_WATER");
                assertEquals(waving ? 20500 : 20000, profile.waterId(20000, 20400), settings.toString());
                assertFalse(profile.nonSolidPanels());

                // ShaderPack.sourceProvider hides both stages of a disabled pass.
                var configuration = new Properties();
                configuration.load(new StringReader(PropertiesPreprocessor.preprocessSource(
                        Files.readString(root.resolve("shaders.properties")), options, environment)));
                String condition = configuration.getProperty("program.world-1/shadow.enabled");
                boolean grid = options.getOptionValues().getBooleanValueOrDefault("MULTICOLORED_BLOCKLIGHT");
                Function<String, String> active = path -> path.startsWith("/world-1/shadow.") ? null : resolved.get(path);
                var inspected = BslNetherShadow.forInspection(active, condition, options, environment);
                assertEquals(waving && !grid, BslStationaryWater.matches(ROOTS, inspected));
                assertNull(active.apply("/world-1/shadow.fsh"));
                assertFalse(BslStationaryWater.matches(ROOTS,
                        BslNetherShadow.forInspection(active, "SHADOW", options, environment)));
                for (String stage : List.of("/world-1/shadow.vsh", "/world-1/shadow.fsh",
                        "/world0/shadow.fsh", "/world1/shadow.vsh", "/world-1/gbuffers_water.fsh")) {
                    Function<String, String> partial = path -> path.equals(stage) ? null : resolved.get(path);
                    assertFalse(BslStationaryWater.matches(ROOTS,
                            BslNetherShadow.forInspection(partial, condition, options, environment)), stage);
                }
                var absent = loadIncludes(root, files.stream()
                        .filter(path -> !path.getPathString().equals("/world-1/shadow.fsh"))
                        .toList());
                assertFalse(BslStationaryWater.matches(ROOTS, BslNetherShadow.forInspection(active, condition,
                        new ShaderPackOptions(absent, settings), environment)));
                assertFalse(ShaderSurfaceProfile.inspect(ROOTS, resolved::get, id -> id == 20500, mapped).stationaryWater());
                assertFalse(ShaderSurfaceProfile.inspect(Set.of("/world0", "/world1"), resolved::get,
                        id -> false, mapped).stationaryWater());
                resolved.put("/world1/shadow.gsh", "void main() {}");
                assertFalse(ShaderSurfaceProfile.inspect(ROOTS, resolved::get, id -> false, mapped).stationaryWater());
                resolved.remove("/world1/shadow.gsh");
                for (String path : resolved.keySet()) {
                    String original = resolved.get(path);
                    resolved.put(path, original + "\nint edited = int(mc_Entity.x);\n");
                    assertFalse(ShaderSurfaceProfile.inspect(ROOTS, resolved::get, id -> false, mapped).stationaryWater(), path);
                    String write = path.endsWith(".vsh") ? "gl_Position = vec4(0.0);" : "discard;";
                    for (String edit : List.of("if (true) return;", write, "imageStore(grid, ivec2(0), vec4(0));")) {
                        resolved.put(path, original.replace("void main() {", "void main() {\n" + edit));
                        assertFalse(ShaderSurfaceProfile.inspect(ROOTS, resolved::get, id -> false, mapped).stationaryWater(), path);
                    }
                    resolved.put(path, original);
                }
            }
        }
    }
}
