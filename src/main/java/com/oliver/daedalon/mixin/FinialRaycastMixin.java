package com.oliver.daedalon.mixin;

import com.oliver.daedalon.block.DecorOverhangs;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.BlockState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockView.class)
public interface FinialRaycastMixin {
    @WrapOperation(method="raycast(Lnet/minecraft/world/RaycastContext;)Lnet/minecraft/util/hit/BlockHitResult;",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/BlockView;raycast(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;Ljava/lang/Object;Ljava/util/function/BiFunction;Ljava/util/function/Function;)Ljava/lang/Object;"))
    private Object daedalon$withRayType(Vec3d start,Vec3d end,Object context,
                                       java.util.function.BiFunction<?,?,?> step,java.util.function.Function<?,?> miss,
                                       Operation<Object> original) {
        if (!com.oliver.daedalon.block.FinialRaycast.active((BlockView)this))
            return original.call(start,end,context,step,miss);
        var prior=DecorOverhangs.CURRENT_RAY.get();
        DecorOverhangs.CURRENT_RAY.set((RaycastContext)context);
        try { return original.call(start,end,context,step,miss); }
        finally {
            if (prior==null) DecorOverhangs.CURRENT_RAY.remove();
            else DecorOverhangs.CURRENT_RAY.set(prior);
        }
    }
    @ModifyReturnValue(method="raycastBlock",at=@At("RETURN"))
    default BlockHitResult daedalon$targetFittedFinial(BlockHitResult original,Vec3d start,Vec3d end,
                                                      BlockPos pos,VoxelShape shape,BlockState state) {
        return DecorOverhangs.closest((BlockView)this,start,end,pos,state,original,DecorOverhangs.CURRENT_RAY.get());
    }
}
