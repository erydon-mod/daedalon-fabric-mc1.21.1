package com.oliver.daedalon.mixin.client.iris;

import net.irisshaders.iris.helpers.StringPair;
import net.irisshaders.iris.shaderpack.IdMap;
import net.irisshaders.iris.shaderpack.option.ShaderPackOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.nio.file.Path;

@Mixin(value = IdMap.class, remap = false)
public interface SurfaceIdMapAccessor {
    @Invoker("<init>")
    static IdMap daedalon$read(Path root, ShaderPackOptions options, Iterable<StringPair> environment) {
        throw new AssertionError("Missing Iris ID map invoker");
    }
}
