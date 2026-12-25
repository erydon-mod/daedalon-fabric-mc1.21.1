package com.oliver.daedalon.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.daedalon.block.CapitalSupportPlacement;
import com.oliver.daedalon.block.FinialSupportPlacement;
import com.oliver.daedalon.block.FountainAssemblyPlacement;
import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.TallDecorPlacement;
import com.oliver.daedalon.item.DaedalonBlockPick;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "writeNbtToBlockEntity", at = @At("RETURN"))
    private static void daedalon$syncCopiedBowls(World world, PlayerEntity player, BlockPos pos,
                                                 ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && DaedalonBlockPick.copied(stack)) {
            FountainBasinBlock.refreshAssembly(world, pos, world.getBlockState(pos));
        }
    }

    @WrapOperation(method = "getPlacementState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/Block;getPlacementState(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/block/BlockState;"))
    private BlockState daedalon$checkPickedFootprint(Block block, ItemPlacementContext context, Operation<BlockState> original) {
        BlockState ordinary = original.call(block, context);
        return DaedalonBlockPick.copied(context.getStack()) && DaedalonBlockPick.owns(block.getDefaultState())
                ? DaedalonBlockPick.placement(block, context, ordinary) : ordinary;
    }

    @Inject(method = "useOnBlock", at = @At("HEAD"), cancellable = true)
    private void daedalon$attachFountainComponent(
            ItemUsageContext context,
            CallbackInfoReturnable<ActionResult> callback
    ) {
        ActionResult result = FountainAssemblyPlacement.tryAttach(
                context,
                ((BlockItem) (Object) this).getBlock()
        );
        if (result != null) {
            callback.setReturnValue(result);
        }
    }

    @ModifyVariable(
            method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;",
            at = @At("HEAD"),
            argsOnly = true
    )
    private ItemPlacementContext daedalon$placeAboveTallDecor(ItemPlacementContext context) {
        var block=((BlockItem) (Object) this).getBlock();
        return FinialSupportPlacement.redirect(CapitalSupportPlacement.redirect(TallDecorPlacement.redirect(context),block),block);
    }
}
