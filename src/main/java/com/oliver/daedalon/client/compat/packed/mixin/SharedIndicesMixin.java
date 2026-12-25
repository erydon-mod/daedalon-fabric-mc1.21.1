package com.oliver.daedalon.client.compat.packed.mixin;

import com.oliver.daedalon.client.compat.packed.CompactIndexBuffer;
import com.oliver.daedalon.client.compat.packed.TriangleDraws;
import com.oliver.daedalon.client.compat.packed.TriangleIndices;

import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.render.chunk.SharedQuadIndexBuffer;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

@Mixin(value = SharedQuadIndexBuffer.class, remap = false)
abstract class SharedIndicesMixin implements CompactIndexBuffer {
    @Shadow @Final private SharedQuadIndexBuffer.IndexType indexType;
    @Shadow private int maxPrimitives;

    @Shadow
    private void grow(CommandList commands, int quads) {
        throw new AssertionError();
    }

    @Unique private boolean daedalon$extend;
    @Unique private int daedalon$capacity;

    @Override
    public long daedalon$triangleOffset() {
        return 6L * Integer.BYTES * daedalon$capacity;
    }

    @Inject(method = "grow", at = @At("HEAD"))
    private void daedalon$allocate(CommandList commands, int quads, CallbackInfo ci) {
        daedalon$extend =
                indexType == SharedQuadIndexBuffer.IndexType.INTEGER
                        && TriangleIndices.fitsExtendedBuffer(quads)
                        && (daedalon$capacity > 0 || TriangleDraws.requested());
        daedalon$capacity = 0;
    }

    @ModifyConstant(method = "grow", constant = @Constant(intValue = 6), require = 1)
    private int daedalon$elements(int regular) {
        return daedalon$extend ? 9 : regular;
    }

    @Redirect(
            method = "grow",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/caffeinemc/mods/sodium/client/render/chunk/SharedQuadIndexBuffer$IndexType;"
                                        + "createIndexBuffer(Ljava/nio/ByteBuffer;I)V"))
    private void daedalon$fill(SharedQuadIndexBuffer.IndexType type, ByteBuffer data, int quads) {
        type.createIndexBuffer(data, quads);
        if (daedalon$extend) TriangleIndices.append(data, quads);
    }

    @Inject(method = "grow", at = @At("RETURN"))
    private void daedalon$ready(CommandList commands, int quads, CallbackInfo ci) {
        if (daedalon$extend) daedalon$capacity = quads;
    }

    @Inject(method = "ensureCapacity", at = @At("RETURN"))
    private void daedalon$extendExisting(CommandList cmd, int elements, CallbackInfo ci) {
        if (daedalon$capacity == 0
                && indexType == SharedQuadIndexBuffer.IndexType.INTEGER
                && TriangleDraws.requested()
                && TriangleIndices.fitsExtendedBuffer(maxPrimitives)) grow(cmd, maxPrimitives);
    }
}
