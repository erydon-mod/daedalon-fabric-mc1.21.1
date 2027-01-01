package com.oliver.daedalon.mixin.client.iris;

import com.oliver.daedalon.block.PanelBlock;
import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.client.model.obj.ShaderSurfaceProfile;
import com.oliver.daedalon.client.model.obj.PanelShaderMaterialIds;
import com.oliver.daedalon.client.model.obj.LanternShaderMaterialIds;
import com.oliver.daedalon.registry.ModBlocks;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkMeshFormats;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WorldRenderingSettings.class, remap = false)
abstract class WorldRenderingSettingsMixin implements ShaderSurfaceProfile.Provider {
    @Shadow private boolean reloadRequired;
    @Unique private volatile ShaderSurfaceProfile daedalon$profile;

    @Override public ShaderSurfaceProfile daedalon$surfaceProfile() {
        return daedalon$profile == null ? ShaderSurfaceProfile.NATIVE : daedalon$profile;
    }

    // Iris 1.8.8 switches to COMPACT in VanillaRenderingPipeline without
    // clearing its old block-state map. Retire the shader ID at that point.
    @Inject(method = "setVertexFormat", at = @At("HEAD"), remap = false)
    private void daedalon$clearSurfaceProfile(ChunkVertexType format, CallbackInfo ci) {
        if (format != ChunkMeshFormats.COMPACT) return;
        if (daedalon$surfaceProfile().stationaryWater()) reloadRequired = true;
        daedalon$profile = ShaderSurfaceProfile.NATIVE;
    }

    @ModifyVariable(method = "setBlockStateIds", at = @At("HEAD"), argsOnly = true, remap = false)
    private Object2IntMap<BlockState> daedalon$classifySurfacePanels(Object2IntMap<BlockState> ids) {
        var profile = ids == null ? ShaderSurfaceProfile.NATIVE : Iris.getCurrentPack()
                .map(ShaderSurfaceProfile::of).orElse(ShaderSurfaceProfile.NATIVE);
        // Iris can reuse equal tables after a pack switch. The water ID is
        // written into vertices, so changing its interpretation requires a rebuild.
        if (profile.stationaryId() != daedalon$surfaceProfile().stationaryId()) reloadRequired = true;
        daedalon$profile = profile;
        // ERYDON classifies the returned BlockMaterialMapping map before Iris passes it here.
        // It deliberately skips luminous states, so preserve each lantern's matching OFF surface.
        var surfaces = LanternShaderMaterialIds.inheritOffSurfaceIds(ids,
                ModBlocks.blocks().stream().filter(block -> block instanceof LanternBlock)
                        .flatMap(block -> block.getStateManager().getStates().stream())
                        .filter(state -> state.get(LanternBlock.LIT)).toList(),
                state -> state.with(LanternBlock.LIT, false));
        var adjusted = !profile.nonSolidPanels() ? surfaces : PanelShaderMaterialIds.classify(surfaces,
                java.util.stream.Stream.concat(
                        ModBlocks.blocks().stream().filter(block -> block instanceof PanelBlock || block instanceof LanternBlock),
                        java.util.stream.Stream.of(ModBlocks.lanternPart(),ModBlocks.lanternChain()))
                        .filter(java.util.Objects::nonNull)
                        .flatMap(block -> block.getStateManager().getStates().stream()).toList(),
                Fluids.WATER.getDefaultState().getBlockState(), Blocks.LADDER.getDefaultState());
        if (surfaces != ids) {
            org.slf4j.LoggerFactory.getLogger("Daedalon/PanelShaders")
                    .info("Preserved mapped OFF-state surface materials on unmapped lit lantern states");
        }
        if (adjusted != surfaces) {
            org.slf4j.LoggerFactory.getLogger("Daedalon/PanelShaders")
                    .info("Classified unmapped panels and lanterns as non-solid Complementary reflection surfaces");
        }
        return adjusted;
    }
}
