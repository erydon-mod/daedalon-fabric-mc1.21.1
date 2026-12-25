package com.oliver.daedalon.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.oliver.daedalon.block.LandingParticleSurface;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LivingEntity.class)
abstract class LandingParticlesMixin {
    // The server knows the exact supporting cell. Clients only receive the
    // effect's state and a spread of positions above the struck surface.
    @ModifyArg(method = "fall", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/particle/BlockStateParticleEffect;<init>(Lnet/minecraft/particle/ParticleType;Lnet/minecraft/block/BlockState;)V"),
            index = 1, require = 1)
    private BlockState daedalon$landingSurface(BlockState state, @Local(argsOnly = true) BlockPos pos) {
        return LandingParticleSurface.resolve(((LivingEntity)(Object)this).getWorld(), pos, state);
    }
}
