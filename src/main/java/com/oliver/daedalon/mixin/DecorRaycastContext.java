package com.oliver.daedalon.mixin;

import net.minecraft.world.RaycastContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RaycastContext.class)
public interface DecorRaycastContext {
    @Accessor("shapeType") RaycastContext.ShapeType daedalon$type();
}
