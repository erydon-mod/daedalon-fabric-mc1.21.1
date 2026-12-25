package com.oliver.daedalon.mixin.client.axiom;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.oliver.daedalon.block.DecorBuilderTarget;
import com.oliver.daedalon.item.DaedalonBlockPick;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.moulberry.axiom.GeneralGameFeatures", remap = false)
abstract class PropertyPickMixin {
    // Only the active builder slot cancels vanilla picking here. Leave editor
    // masks, ordinary picking and Axiom releases without this hook alone.
    @Inject(method = "injectPickHead", require = 0, remap = false, at = @At(value = "INVOKE",
            target = "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;cancel()V"))
    private static void daedalon$builderTarget(MinecraftClient client, float tickDelta, CallbackInfo pick, CallbackInfo ci) {
        var camera = client.getCameraEntity();
        if (client.world != null && camera != null && client.crosshairTarget instanceof BlockHitResult hit) {
            client.crosshairTarget = DecorBuilderTarget.resolve(client.world, camera.getCameraPosVec(tickDelta),
                    camera.getRotationVec(1.0F), hit);
        }
    }

    @WrapOperation(method = "tryAxiomPickBlock", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/block/Block;getPickStack(Lnet/minecraft/world/WorldView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)Lnet/minecraft/item/ItemStack;"))
    private static ItemStack daedalon$pickStack(Block block, WorldView world, BlockPos pos, BlockState state,
                                              Operation<ItemStack> original, @Local(argsOnly = true, ordinal = 2) boolean copy) {
        return DaedalonBlockPick.owns(state) ? DaedalonBlockPick.pick(world, pos, state, copy)
                : original.call(block, world, pos, state);
    }

    // The item already carries the owner's state, including when the aimed cell was a helper.
    @ModifyVariable(method = "tryAxiomPickBlock", at = @At("LOAD"), index = 5, argsOnly = true)
    private static boolean daedalon$keepOwnerProperties(boolean copy, @Local(index = 6) BlockState state) {
        return copy && !DaedalonBlockPick.owns(state);
    }

    @WrapOperation(method = "tryAxiomPickBlock", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/World;getBlockEntity(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/entity/BlockEntity;"))
    private static BlockEntity daedalon$keepOwnerData(World world, BlockPos pos, Operation<BlockEntity> original) {
        return DaedalonBlockPick.owns(world.getBlockState(pos)) ? null : original.call(world, pos);
    }
}
