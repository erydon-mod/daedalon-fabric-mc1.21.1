package com.oliver.daedalon.mixin.client.conquest;

import com.oliver.daedalon.client.DaedalonPropertyPickGesture;
import com.oliver.daedalon.item.DaedalonBlockPick;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.conquestrefabricated.client.events.BlockPicker", remap = false)
abstract class ConquestFamilyPickMixin {
    // A non-empty gather result bypasses the normal picker. Conquest also writes the directionless
    // stack into the hotbar before returning, so let our block's own pick run before either write.
    @Inject(method = "onPick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void daedalon$useFamilyPick(CallbackInfoReturnable<ItemStack> callback) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != null && client.crosshairTarget instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && DaedalonPropertyPickGesture.isCopying()
                && DaedalonBlockPick.owns(client.world.getBlockState(hit.getBlockPos()))) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
