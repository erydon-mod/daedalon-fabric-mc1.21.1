package com.oliver.daedalon.client.model.obj;

import net.irisshaders.iris.helpers.StringPair;
import net.irisshaders.iris.shaderpack.include.AbsolutePackPath;
import net.irisshaders.iris.shaderpack.include.IncludeProcessor;
import net.irisshaders.iris.shaderpack.option.ShaderPackOptions;
import net.irisshaders.iris.shaderpack.preprocessor.JcppProcessor;

import java.util.function.Function;

/** Read-only preflight. Never enables a program or changes the Iris source provider. */
public final class BslNetherShadow {
    private static final String PASS = "/world-1/shadow.";

    private BslNetherShadow() {}

    public static Function<String, String> forInspection(Function<String, String> active,
            String condition, ShaderPackOptions options, Iterable<StringPair> environment) {
        // BSL 10.1.10 hides both Nether shadow stages unless its light grid is on.
        // Iris expands SHADOW to 1 in shaders.properties. Validate even the
        // inactive files against the same complete 12-stage pin.
        if (!"1 && MULTICOLORED_BLOCKLIGHT".equals(condition)
                || !options.getOptionValues().getBooleanValueOrDefault("SHADOW")
                || options.getOptionValues().getBooleanValueOrDefault("MULTICOLORED_BLOCKLIGHT")
                || active.apply(PASS + "vsh") != null || active.apply(PASS + "fsh") != null) {
            return active;
        }
        var includes = new IncludeProcessor(options.getIncludes());
        return path -> {
            String live = active.apply(path);
            if (live != null || !path.startsWith(PASS)) return live;
            var lines = includes.getIncludedFile(AbsolutePackPath.fromAbsolutePath(path));
            return lines == null ? null : JcppProcessor.glslPreprocessSource(String.join("\n", lines) + "\n", environment);
        };
    }
}
