package com.oliver.daedalon.benchmark.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.oliver.daedalon.benchmark.BenchmarkClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.integrated.IntegratedServerLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(IntegratedServerLoader.class)
abstract class WorldPromptMixin {
    @ModifyVariable(method = "start(Lnet/minecraft/client/gui/screen/Screen;Ljava/lang/String;ZZ)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean acceptDisposableWorld(boolean checkBackup, @Local(argsOnly = true) String folder) {
        return checkBackup && !(BenchmarkClient.WORLD.equals(folder)
                && BenchmarkClient.isDisposable(MinecraftClient.getInstance().runDirectory.toPath()));
    }
}
