package com.oliver.daedalon.mixin;

import com.oliver.daedalon.compat.ReiTagCompatibility;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class DaedalonMixinPlugin implements IMixinConfigPlugin {
    private boolean reportedPackedTerrain;
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".ReiTagNodesMixin")) {
            return ReiTagCompatibility.isOwner();
        }
        FabricLoader loader = FabricLoader.getInstance();
        if (mixinClassName.contains(".compat.lithium.")) return loader.isModLoaded("lithium");
        if (mixinClassName.contains(".compat.starlight.")) {
            return matches(loader, "starlight", "1.1.3-1.20.1+fabric.981937a");
        }
        if (mixinClassName.startsWith("com.oliver.daedalon.client.compat.packed.mixin.")) {
            // These mixins use Sodium's private 0.6.13 draw layout and Iris 1.8.8 shader programs.
            boolean supported = matches(loader, "sodium", "0.6.13+mc1.21.1")
                    && matches(loader, "iris", "1.8.8+mc1.21.1")
                    && getClass().getClassLoader().getResource(
                            "com/llamalad7/mixinextras/injector/wrapmethod/WrapMethod.class") != null
                    && !loader.isModLoaded("daedalon_packed_triangle_probe");
            if (!reportedPackedTerrain && Boolean.getBoolean("daedalon.debug.packedTerrain")) {
                reportedPackedTerrain = true;
                org.slf4j.LoggerFactory.getLogger("Daedalon/PackedTerrain")
                        .info("Packed terrain renderer compatibility matched: {}", supported);
            }
            return supported;
        }
        if (mixinClassName.contains(".client.rei.")) {
            return loader.isModLoaded("roughlyenoughitems");
        }
        if (mixinClassName.contains(".client.jei.")) {
            return loader.isModLoaded("jei");
        }
        if (mixinClassName.contains(".client.emi.")) {
            return loader.isModLoaded("emi");
        }
        if (mixinClassName.contains(".client.sodium.") || mixinClassName.contains(".client.frapi.")) {
            return matches(loader, "sodium", "0.6.13+mc1.21.1");
        }
        if (mixinClassName.contains(".client.indigo.")) {
            return loader.isModLoaded("fabric-renderer-indigo")
                    && !loader.isModLoaded("sodium");
        }
        if (mixinClassName.endsWith(".client.iris.SurfaceShaderPackMixin")
                || mixinClassName.endsWith(".client.iris.SurfaceIdMapAccessor")
                || mixinClassName.endsWith(".client.iris.WorldRenderingSettingsMixin")
                || mixinClassName.endsWith(".client.iris.ComplementaryWaterProgramMixin")) {
            return matches(loader, "iris", "1.8.8+mc1.21.1");
        }
        if (mixinClassName.endsWith(".client.iris.XHFPTerrainVertexMixin")) {
            return matches(loader, "iris", "1.8.8+mc1.21.1") && matches(loader, "sodium", "0.6.13+mc1.21.1");
        }
        if (mixinClassName.contains(".client.conquest.")) {
            return loader.isModLoaded("conquest");
        }
        if (mixinClassName.contains(".client.axiom.")) {
            return loader.isModLoaded("axiom");
        }
        return true;
    }

    private static boolean matches(FabricLoader loader, String id, String version) {
        return loader.getModContainer(id).map(mod -> version.equals(mod.getMetadata()
                .getVersion().getFriendlyString())).orElse(false);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName,
                         ClassNode targetClass,
                         String mixinClassName,
                         IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName,
                          ClassNode targetClass,
                          String mixinClassName,
                          IMixinInfo mixinInfo) {
    }
}
