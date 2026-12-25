package com.oliver.daedalon.benchmark.gpu.mixin;

import com.oliver.daedalon.benchmark.gpu.DetailedGpuTimings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.LinkedHashMap;
import java.util.Map;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.oliver.erydon.recorder.GpuStageRecorder", remap = false)
abstract class RecorderDetailsMixin {
    @Unique private DetailedGpuTimings daedalon$details;
    @Unique private Map<String, Object> daedalon$result;

    // Both supported recorder versions open one probe only after selecting a slot.
    @Inject(method = "openFrame", at = @At(value = "INVOKE",
            target = "Lcom/oliver/erydon/recorder/GpuStageRecorder$Backend;timestamp(I)V", shift = At.Shift.AFTER))
    private void sample(CallbackInfo callback) {
        if (daedalon$details == null) daedalon$details = new DetailedGpuTimings();
        daedalon$details.open();
    }

    @Inject(method = "closeFrame", at = @At("HEAD"))
    private void finishFrame(CallbackInfo callback) {
        if (daedalon$details != null) daedalon$details.close();
    }

    @Inject(method = "finish", at = @At("RETURN"), cancellable = true)
    private void appendEvidence(CallbackInfoReturnable<Map<String, Object>> callback) {
        if (daedalon$details == null) return;
        if (daedalon$result == null) {
            var result = new LinkedHashMap<>(callback.getReturnValue());
            result.put("daedalonGpuDetails", daedalon$details.finish());
            daedalon$result = Map.copyOf(result);
        }
        callback.setReturnValue(daedalon$result);
    }
}
