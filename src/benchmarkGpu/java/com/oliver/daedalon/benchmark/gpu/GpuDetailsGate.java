package com.oliver.daedalon.benchmark.gpu;

import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class GpuDetailsGate implements IMixinConfigPlugin {
    private boolean enabled;

    @Override public void onLoad(String packageName) {
        var loader = FabricLoader.getInstance();
        enabled = Boolean.getBoolean("daedalon.bench") && Boolean.getBoolean("daedalon.bench.gpuDetails")
                && Files.isRegularFile(loader.getGameDir().resolve("DAEDALON_BENCHMARK_DISPOSABLE"))
                && exact("sodium", "0.5.13+mc1.20.1") && exact("iris", "1.7.6+mc1.20.1")
                && (exact("erydon_frame_recorder", "1.1.1") || exact("erydon_frame_recorder", "1.1.2"));
    }
    private static boolean exact(String id, String version) {
        return FabricLoader.getInstance().getModContainer(id)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals(version)).orElse(false);
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return enabled; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
}
