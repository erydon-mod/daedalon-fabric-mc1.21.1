package com.oliver.daedalon.client.model.obj;

import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;

/** One material table serves all dimensions. Qualify it before any programs are built. */
public record ShaderSurfaceProfile(int stationaryId, boolean nonSolidPanels) {
    private static final Pattern MATERIAL_WRITE = Pattern.compile(
            "\\bmat\\s*(?:\\+\\+|--|(?:[+*/%&|^-]|<<|>>)?=(?!=))|(?:\\+\\+|--)\\s*mat\\b");
    public static final ShaderSurfaceProfile NATIVE = new ShaderSurfaceProfile(0, false);

    public boolean stationaryWater() {
        return stationaryId != 0;
    }

    public int waterId(int water, int cauldron) {
        if (stationaryId == BslStationaryWater.ID && water == 20000 && cauldron == 20400) return stationaryId;
        return stationaryId == 32001 ? ContainedWaterShaderIds.stationaryWater(water, cauldron) : water;
    }

    public interface Provider {
        ShaderSurfaceProfile daedalon$surfaceProfile();
    }

    public static ShaderSurfaceProfile of(Object holder) {
        return holder instanceof Provider provider ? provider.daedalon$surfaceProfile() : NATIVE;
    }

    public static ShaderSurfaceProfile inspect(Set<String> roots, Function<String, String> source,
                                               IntPredicate assigned, BiPredicate<Integer, String> mapped) {
        if (roots.isEmpty()) return NATIVE;
        if (mapped.test(20000, "water")) {
            if (mapped.test(32000, "water") || !mapped.test(20400, "water_cauldron")
                    || assigned.test(BslStationaryWater.ID)) return NATIVE;
            return BslStationaryWater.matches(roots, source)
                    ? new ShaderSurfaceProfile(BslStationaryWater.ID, false) : NATIVE;
        }
        if (!mapped.test(32000, "water")) return NATIVE;
        boolean water = !assigned.test(32001) && mapped.test(10049, "water_cauldron");
        boolean panels = !assigned.test(5000) && mapped.test(10721, "ladder");
        for (String root : roots) {
            // Rethinking Voxels shares the banner and numeric vocabulary but classifies
            // primitives in a shadow geometry shader. Neither alias is proven there.
            if (extraStage(root + "/shadow", source)) return NATIVE;
            String shadow = source.apply(root + "/shadow.vsh");
            if (!vertex(shadow) || !shadow.contains("if (mat == 32000) { // Water")) return NATIVE;
            if ((shadow.contains("UpdateSceneVoxelMap(") && !shadow.contains("abs(mat - 5000) <= 4999"))
                    || (shadow.contains("UpdateVoxelMap(") && !shadow.contains("mat < 10000"))) panels = false;
            String fragment = source.apply(root + "/shadow.fsh");
            if (fragment == null || !fragment.contains("flat in int mat;")
                    || !fragment.contains("if (mat == 32000) { // Water")) return NATIVE;
            if (!water) continue;
            water = !fragment.contains("32001") && !extraStage(root + "/gbuffers_water", source)
                    && vertex(source.apply(root + "/gbuffers_water.vsh"))
                    && ComplementaryBasinWater.supports(source.apply(root + "/gbuffers_water.fsh"));
        }
        return new ShaderSurfaceProfile(water ? 32001 : 0, panels);
    }

    static boolean extraStage(String program, Function<String, String> source) {
        return source.apply(program + ".gsh") != null || source.apply(program + ".tcs") != null
                || source.apply(program + ".tes") != null;
    }

    private static boolean vertex(String source) {
        if (source == null) return false;
        var writes = MATERIAL_WRITE.matcher(source);
        String read = "mat = int(mc_Entity.x + 0.5);";
        return source.contains("Complementary Shaders by EminGT")
                && source.contains("flat out int mat;") && !source.contains("32001")
                && writes.find() && writes.start() == source.indexOf(read) && !writes.find();
    }
}
