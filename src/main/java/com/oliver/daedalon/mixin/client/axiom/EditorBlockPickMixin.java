package com.oliver.daedalon.mixin.client.axiom;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.daedalon.Daedalon;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.moulberry.axiom.editor.EditorUI", remap = false)
abstract class EditorBlockPickMixin {
    @WrapOperation(method = {"handleBasicInputs", "drawOverlayInternal"}, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/world/ClientWorld;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;", remap = true))
    private static BlockState daedalon$plainEditorPick(ClientWorld world, BlockPos pos, Operation<BlockState> original) {
        BlockState state = original.call(world, pos);
        if (!Daedalon.MOD_ID.equals(Registries.BLOCK.getId(state.getBlock()).getNamespace())) return state;
        if (state.getBlock().asItem() == Items.AIR) {
            // Hidden footprint cells expose their owner through normal block picking.
            var picked = state.getBlock().getPickStack(world, pos, state);
            if (picked.getItem() instanceof BlockItem item) return item.getBlock().getDefaultState();
            return state;
        }
        return state.getBlock().getDefaultState();
    }
}
