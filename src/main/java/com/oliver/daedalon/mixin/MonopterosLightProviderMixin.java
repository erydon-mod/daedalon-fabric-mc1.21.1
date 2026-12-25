package com.oliver.daedalon.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.oliver.daedalon.block.MonopterosLightOcclusion;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkLightProvider.class)
abstract class MonopterosLightProviderMixin {
    @ModifyReturnValue(method = "isTrivialForLighting", at = @At("RETURN"))
    private static boolean daedalon$keepDirectionalState(boolean trivial, BlockState state) {
        return trivial && !MonopterosLightOcclusion.canOcclude(state);
    }

    @Inject(method = "getOpaqueShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/Direction;)Lnet/minecraft/util/shape/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private static void daedalon$directionalShape(BlockView world, BlockPos pos, BlockState state,
                                                   Direction face, CallbackInfoReturnable<VoxelShape> result) {
        if (MonopterosLightOcclusion.blocksFace(state, face)) result.setReturnValue(VoxelShapes.fullCube());
    }

    @Inject(method = "getRealisticOpacity", at = @At("HEAD"), cancellable = true)
    private static void daedalon$directionalOpacity(BlockView world, BlockState fromState, BlockPos fromPos,
                                                     BlockState toState, BlockPos toPos, Direction direction,
                                                     int opacity, CallbackInfoReturnable<Integer> result) {
        if (MonopterosLightOcclusion.blocksFace(fromState, direction)
                || MonopterosLightOcclusion.blocksFace(toState, direction.getOpposite())) {
            result.setReturnValue(16);
        }
    }
}
