package com.oliver.daedalon.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.daedalon.item.DaedalonBlockPick;
import com.oliver.daedalon.client.DaedalonPropertyPickGesture;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftClient.class)
abstract class CreativePickMixin {
    @WrapOperation(method = "doItemPick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/Block;getPickStack(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack daedalon$pickItem(Block block, BlockView world, BlockPos pos, BlockState state,
                                       Operation<ItemStack> original) {
        return DaedalonBlockPick.owns(state) ? DaedalonBlockPick.pick(world, pos, state, DaedalonPropertyPickGesture.isCopying())
                : original.call(block, world, pos, state);
    }
}
