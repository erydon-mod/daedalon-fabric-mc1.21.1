package com.oliver.daedalon.mixin.client.iris;

import com.google.common.collect.ImmutableList;
import com.oliver.daedalon.client.model.obj.BslNetherShadow;
import com.oliver.daedalon.client.model.obj.BslStationaryWater;
import com.oliver.daedalon.client.model.obj.ShaderSurfaceProfile;
import net.irisshaders.iris.helpers.StringPair;
import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.include.AbsolutePackPath;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.irisshaders.iris.shaderpack.option.ShaderPackOptions;
import net.irisshaders.iris.shaderpack.properties.ShaderProperties;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Mixin(value = ShaderPack.class, remap = false)
abstract class SurfaceShaderPackMixin implements ShaderSurfaceProfile.Provider {
    @Shadow @Final private ShaderPackOptions shaderPackOptions;
    @Shadow @Final private ShaderProperties shaderProperties;
    @Shadow @Final private Function<AbsolutePackPath, String> sourceProvider;
    @Shadow @Final private List<String> dimensionIds;
    @Shadow private Map<NamespacedId, String> dimensionMap;
    @Unique private ShaderSurfaceProfile daedalon$profile;

    @Override public ShaderSurfaceProfile daedalon$surfaceProfile() {
        return daedalon$profile == null ? ShaderSurfaceProfile.NATIVE : daedalon$profile;
    }

    @Inject(method = "<init>(Ljava/nio/file/Path;Ljava/util/Map;Lcom/google/common/collect/ImmutableList;Z)V",
            at = @At(value = "NEW", target = "net/irisshaders/iris/shaderpack/programs/ProgramSet"),
            remap = false, require = 0)
    private void daedalon$checkSurfaces(Path root, Map<String, String> changes,
                                         ImmutableList<StringPair> environment, boolean isZip, CallbackInfo ci) {
        var options = shaderPackOptions.getOptionSet();
        if (!options.getStringOptions().containsKey("RP_MODE")
                && !(options.getStringOptions().containsKey("MATERIAL_FORMAT") && options.isBooleanOption("WAVING_WATER"))) return;
        var log = LoggerFactory.getLogger("Daedalon/SurfaceShaders");
        try {
            // Iris normally creates this after the base programs. Do not redirect
            // that constructor: ERYDON may already own it, and is optional.
            var ids = SurfaceIdMapAccessor.daedalon$read(root, shaderPackOptions, environment);
            var roots = new HashSet<String>();
            for (String folder : dimensionIds) roots.add("/" + folder);
            String base = dimensionMap.getOrDefault(new NamespacedId("*", "*"), "");
            roots.add(base.isEmpty() ? "" : "/" + base);
            Function<String, String> stages = path -> sourceProvider.apply(AbsolutePackPath.fromAbsolutePath(path));
            if (options.getStringOptions().containsKey("MATERIAL_FORMAT") && options.isBooleanOption("WAVING_WATER")) {
                stages = BslNetherShadow.forInspection(stages,
                        shaderProperties.getConditionallyEnabledPrograms().get("world-1/shadow"),
                        shaderPackOptions, environment);
            }
            daedalon$profile = ShaderSurfaceProfile.inspect(roots, stages,
                    id -> !ids.getBlockProperties().getOrDefault(id, List.of()).isEmpty()
                            || !ids.getTagEntries().getOrDefault(id, List.of()).isEmpty(),
                    (id, name) -> ids.getBlockProperties().getOrDefault(id.intValue(), List.of()).stream()
                            .anyMatch(entry -> entry.id().equals(new NamespacedId("minecraft", name))
                                    && entry.propertyPredicates().isEmpty()));
            if (daedalon$profile.stationaryId() == BslStationaryWater.ID) {
                log.info("Using native BSL modded water for stationary surfaces (20500)");
            } else if (!daedalon$profile.nonSolidPanels() || !daedalon$profile.stationaryWater()) {
                log.info("Keeping native paths for unverified stages or occupied material IDs (stationary water={}, panels={})",
                        daedalon$profile.stationaryWater(), daedalon$profile.nonSolidPanels());
            }
        } catch (RuntimeException | LinkageError unavailable) {
            log.info("Keeping native paths: material preflight unavailable ({})", unavailable.getClass().getSimpleName());
        }
    }
}
