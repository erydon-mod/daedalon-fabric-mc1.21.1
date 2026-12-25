package com.oliver.daedalon.mixin;

import com.oliver.daedalon.block.TallDecorPlacement;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/** Validates mining reach against a Daedalon model's real extended outline. */
@Mixin(ServerPlayerInteractionManager.class)
abstract class ServerPlayerInteractionManagerMixin {
    @Shadow
    protected ServerWorld world;

    @WrapOperation(method = "processBlockBreakingAction", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerPlayerEntity;canInteractWithBlockAt(Lnet/minecraft/util/math/BlockPos;D)Z"))
    private boolean daedalon$reachToExtendedOutline(ServerPlayerEntity player, BlockPos pos, double margin,
                                                    Operation<Boolean> original) {
        if (original.call(player, pos, margin)) return true;
        double reach = player.getBlockInteractionRange() + margin;
        return TallDecorPlacement.serverBreakingDistanceSquared(world, player.getEyePos(),
                Vec3d.ofCenter(pos), reach) < reach * reach;
    }
}
