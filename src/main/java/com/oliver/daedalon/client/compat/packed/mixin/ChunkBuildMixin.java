package com.oliver.daedalon.client.compat.packed.mixin;

import com.oliver.daedalon.client.compat.packed.SectionTriangles;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChunkBuilderMeshingTask.class, remap = false)
abstract class ChunkBuildMixin {
    private static final String BUILD =
            "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;"
                    + "Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)"
                    + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;";

    @Inject(method = BUILD, at = @At("HEAD"))
    private void daedalon$begin(CallbackInfoReturnable<ChunkBuildOutput> cir) {
        SectionTriangles.begin();
    }

    @Inject(method = BUILD, at = @At("RETURN"))
    private void daedalon$finish(CallbackInfoReturnable<ChunkBuildOutput> cir) {
        SectionTriangles.finish(cir.getReturnValue());
    }
}
