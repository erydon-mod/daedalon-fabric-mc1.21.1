package com.oliver.daedalon.client.model.obj;

/** Admits the stationary basin ID to Complementary's custom PBR water shading. */
public final class ComplementaryBasinWater {
    private static final String WATER_DISPATCH = "if (mat == 32000) { // Water";
    private static final String BASIN_DISPATCH = "if (mat == 32000 || mat == 32001) { // Water";
    private static final String RANGED_WATER = "if (mat >= 32000) {\n        if (mat < 32004) { // Water";
    private static final String WATER_FOG = "float waterFog = max0(1.0 - exp(lViewPosDifM * 0.075));";
    private static final String BASIN_FLOOR = "if (mat == 32001) waterFog = max(waterFog, 0.48);";

    private ComplementaryBasinWater() { }

    private static boolean candidate(String source) {
        return source != null && source.contains("Complementary Shaders by EminGT")
                && source.contains("Step 2: Water Normals") && source.contains("translucentMultCalculated")
                && !source.contains("32001") && !source.contains("voxelBlockLighting");
    }

    static boolean supports(String source) {
        if (!candidate(source) || !source.contains("flat in int mat;")) return false;
        // Integrated materials can already shade the entire water range.
        String range = "if (mat < 32004) { // Water";
        if (source.contains(range) && !source.contains(WATER_DISPATCH)) {
            return source.indexOf(range) == source.lastIndexOf(range)
                    && (source.contains("if (mat < 32000) {") || source.contains(RANGED_WATER));
        }
        return adaptFragment("gbuffers_water", source) != source;
    }

    public static String adaptFragment(String program, String source) {
        if (!"gbuffers_water".equals(program) || !candidate(source)) return source;
        int dispatch = source.indexOf(WATER_DISPATCH);
        int range = source.indexOf(RANGED_WATER);
        if (range >= 0) {
            // r5.8.1 already admits the basin in its non-IPBR branch. Only set the
            // shallow-water floor, leaving the range, open-water foam and IPBR intact.
            int fog = source.indexOf(WATER_FOG);
            int end = source.indexOf("} else if (mat == 30020) { // Nether Portal", range);
            if (dispatch >= 0 || range != source.lastIndexOf(RANGED_WATER)
                    || fog <= range || fog >= end || fog != source.lastIndexOf(WATER_FOG)
                    || !source.startsWith("\n            color.a *= 0.25 + 0.75 * waterFog;", fog + WATER_FOG.length())) {
                return source;
            }
            int afterFog = fog + WATER_FOG.length();
            return source.substring(0, afterFog) + "\n            " + BASIN_FLOOR + source.substring(afterFog);
        }
        if (dispatch < 0 || source.contains("if (mat < 32004) { // Water")
                || source.indexOf(WATER_DISPATCH, dispatch + WATER_DISPATCH.length()) >= 0) {
            return source;
        }
        // IPBR already handles 32001. This branch is the custom PBR dispatch.
        // Leave the vertex and shadow programs untouched so the water level cannot wave.
        String adapted = source.substring(0, dispatch) + BASIN_DISPATCH
                + source.substring(dispatch + WATER_DISPATCH.length());
        int opticalDepth = adapted.indexOf(WATER_FOG, dispatch + BASIN_DISPATCH.length());
        if (opticalDepth < 0 || opticalDepth != adapted.lastIndexOf(WATER_FOG)) return adapted;
        // The bowl is shallow enough to disappear against light stone with
        // open-water fog density. Set a floor before CU applies WATER_ALPHA_MULT.
        int afterFog = opticalDepth + WATER_FOG.length();
        return adapted.substring(0, afterFog) + "\n                " + BASIN_FLOOR + adapted.substring(afterFog);
    }
}
