package com.oliver.daedalon.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Cancellable;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.util.shape.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
abstract class BlockHitParticlesMixin {
    @ModifyExpressionValue(method = "addBlockBreakingParticles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/BlockState;getOutlineShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/shape/VoxelShape;"))
    private VoxelShape daedalon$skipHitsWithoutBounds(VoxelShape shape, @Cancellable CallbackInfo callback) {
        // An assembly can redirect a hit to a hollow anchor whose own cell has no bounds.
        if (shape.isEmpty()) callback.cancel();
        return shape;
    }
}
