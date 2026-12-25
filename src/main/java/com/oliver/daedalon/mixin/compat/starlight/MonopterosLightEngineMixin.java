package com.oliver.daedalon.mixin.compat.starlight;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.daedalon.block.MonopterosLightOcclusion;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.StarLightEngine", remap = false)
abstract class MonopterosLightEngineMixin {
    @WrapOperation(method = {"performLightIncrease", "performLightDecrease"}, require = 6,
            at = @At(value = "INVOKE", remap = true,
                    target = "Lnet/minecraft/block/BlockState;getCullingFace(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Lnet/minecraft/util/shape/VoxelShape;"))
    private VoxelShape daedalon$directionalShape(BlockState state, BlockView world, BlockPos pos,
                                                Direction face, Operation<VoxelShape> original) {
        return MonopterosLightOcclusion.blocksFace(state, face) ? VoxelShapes.fullCube()
                : original.call(state, world, pos, face);
    }
}
