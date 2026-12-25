package com.oliver.daedalon.mixin;

import com.oliver.daedalon.block.DecorOverhangs;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockCollisionSpliterator;
import net.minecraft.world.CollisionView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.function.BiFunction;

@Mixin(BlockCollisionSpliterator.class)
abstract class DecorCollisionsMixin<T> {
    @Shadow @Final private CollisionView world;
    @Shadow @Final private Box box;
    @Shadow @Final private ShapeContext context;
    @Shadow @Final private boolean forEntity;
    @Shadow @Final private BiFunction<BlockPos.Mutable,VoxelShape,T> resultFunction;
    @Shadow @Final private BlockPos.Mutable pos;
    @Unique private Iterator<DecorOverhangs.Collision> daedalon$extra;

    @Inject(method="computeNext",at=@At("HEAD"),cancellable=true)
    private void daedalon$protrusions(CallbackInfoReturnable<T> ci) {
        if (daedalon$extra==null) daedalon$extra=DecorOverhangs.collisions(world,box,context,forEntity).iterator();
        if (daedalon$extra.hasNext()) {
            var hit=daedalon$extra.next();
            ci.setReturnValue(resultFunction.apply(pos.set(hit.owner()),hit.shape()));
        }
    }
}
