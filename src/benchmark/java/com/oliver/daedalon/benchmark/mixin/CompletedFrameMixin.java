package com.oliver.daedalon.benchmark.mixin;

import com.oliver.daedalon.benchmark.BenchmarkClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
abstract class CompletedFrameMixin {
    @Inject(method = "render(Z)V", at = @At("RETURN"))
    private void completedFrame(boolean tick, CallbackInfo callback) {
        BenchmarkClient.completedFrame((MinecraftClient) (Object) this);
    }

    @Inject(method = {"setScreen", "setOverlay", "onWindowFocusChanged"}, at = @At("HEAD"))
    private void guardInterruption(CallbackInfo callback) {
        BenchmarkClient.interrupted();
    }
}
