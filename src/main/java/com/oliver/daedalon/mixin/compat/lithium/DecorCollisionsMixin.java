package com.oliver.daedalon.mixin.compat.lithium;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.oliver.daedalon.block.DecorOverhangs;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

@Pseudo
@Mixin(targets="net.caffeinemc.mods.lithium.common.entity.LithiumEntityCollisions",remap=false)
abstract class DecorCollisionsMixin {
    @ModifyReturnValue(method="getBlockCollisions",at=@At("RETURN"),remap=false)
    private static List<VoxelShape> daedalon$movement(List<VoxelShape> original,World world,Entity entity,Box box) {
        var extra=DecorOverhangs.collisions(world,box,entity==null?ShapeContext.absent():ShapeContext.of(entity),false);
        if (extra.isEmpty()) return original;
        var result=new ArrayList<>(original);
        for (var hit:extra) result.add(hit.shape());
        return result;
    }

    @ModifyReturnValue(method="doesBoxCollideWithBlocks",at=@At("RETURN"),remap=false)
    private static boolean daedalon$intersects(boolean original,World world,Entity entity,Box box) {
        return original || !DecorOverhangs.collisions(world,box,entity==null?ShapeContext.absent():ShapeContext.of(entity),false).isEmpty();
    }
}
