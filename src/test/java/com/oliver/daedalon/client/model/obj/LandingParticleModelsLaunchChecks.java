package com.oliver.daedalon.client.model.obj;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Landing dust can use any registered state, including invisible collision helpers. */
public final class LandingParticleModelsLaunchChecks {
    private LandingParticleModelsLaunchChecks() {}

    public static void run() throws Exception {
        Path assets = FabricLoader.getInstance().getModContainer("daedalon").orElseThrow()
                .findPath("assets/daedalon").orElseThrow();
        Map<String, String> sprites = meshSprites();
        Set<String> checked = new HashSet<>();
        Set<String> textures = new HashSet<>();
        int blocks = 0;
        int variants = 0;
        try (var states = Files.newDirectoryStream(assets.resolve("blockstates"), "*.json")) {
            for (Path state : states) {
                blocks++;
                for (var variant : json(state).getAsJsonObject("variants").entrySet()) {
                    variants++;
                    String model = variant.getValue().getAsJsonObject().get("model").getAsString();
                    if (!checked.add(model)) continue;
                    require(model.startsWith("daedalon:"), state + " uses " + model);
                    String texture = sprites.get(model);
                    if (texture == null) {
                        Path path = assets.resolve("models/" + model.substring("daedalon:".length()) + ".json");
                        JsonObject metadata = json(path);
                        require(metadata.has("textures") && metadata.getAsJsonObject("textures").has("particle"), model);
                        texture = metadata.getAsJsonObject("textures").get("particle").getAsString();
                        if (model.startsWith("daedalon:block/internal/")) {
                            require(metadata.getAsJsonArray("elements").isEmpty(), model);
                        }
                    }
                    require(texture.startsWith("daedalon:block/"), texture);
                    if (!textures.add(texture)) continue;
                    Path png = assets.resolve("textures/" + texture.substring("daedalon:".length()) + ".png");
                    require(Files.isRegularFile(png), model + " is missing " + png);
                }
            }
        }
        require(!checked.isEmpty(), "No Daedalon models were checked");
        System.out.printf("DAEDALON_LANDING_SPRITES_OK: %d blocks, %d variants, %d models, %d sprites%n",
                blocks, variants, checked.size(), textures.size());
    }

    // Read the same prepared variant table used at bake time, including internal
    // widths and diameters. No duplicate list of material naming rules.
    private static Map<String, String> meshSprites() throws ReflectiveOperationException {
        var field = ObjMeshModelLoadingPlugin.class.getDeclaredField("FAMILIES");
        field.setAccessible(true);
        Map<String, String> sprites = new HashMap<>();
        for (Object family : (List<?>)field.get(null)) {
            for (Object variant : (List<?>)family.getClass().getMethod("variants").invoke(family)) {
                String model = variant.getClass().getMethod("modelId").invoke(variant).toString();
                String sprite = variant.getClass().getMethod("particleTextureId").invoke(variant).toString();
                sprites.put(model, sprite);
            }
        }
        return sprites;
    }

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
