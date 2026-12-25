package com.oliver.daedalon.gametest.mixin;

import com.oliver.daedalon.gametest.DecorOverhangGameTests;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractBlock.AbstractBlockState.class)
abstract class CollisionViewProbeMixin {
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/ShapeContext;)Lnet/minecraft/util/shape/VoxelShape;", at = @At("HEAD"))
    private void daedalonTest$readOwner(BlockView view, BlockPos pos, ShapeContext shapeContext,
                                        CallbackInfoReturnable<VoxelShape> result) {
        DecorOverhangGameTests.onCollisionShape(view, pos);
    }
}
