package com.oliver.daedalon.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.daedalon.Daedalon;
import com.oliver.daedalon.block.DecorOutlineShapes;
import com.oliver.daedalon.block.DecorOverhangs;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldRenderer.class)
abstract class DecorOutlineMixin {
    @WrapOperation(method="drawBlockOutline",at=@At(value="INVOKE",
            target="Lnet/minecraft/block/BlockState;getOutlineShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/ShapeContext;)Lnet/minecraft/util/shape/VoxelShape;"))
    private VoxelShape daedalon$actualPiece(BlockState state,BlockView world,BlockPos pos,ShapeContext context,
                                           Operation<VoxelShape> original) {
        if (MinecraftClient.getInstance().crosshairTarget instanceof DecorOverhangs.PartHit part && part.getBlockPos().equals(pos))
            return part.outline(world, DecorOutlineShapes::compact);
        VoxelShape shape = original.call(state,world,pos,context);
        return Daedalon.MOD_ID.equals(Registries.BLOCK.getId(state.getBlock()).getNamespace())
                ? DecorOutlineShapes.compact(shape) : shape;
    }
}
