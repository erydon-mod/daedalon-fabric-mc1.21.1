package com.oliver.daedalon.client.model.obj;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** BSL 10.1.10 reserves group 205 for modded water. No shader rewriting. */
public final class BslStationaryWater {
    public static final int ID = 20500;
    private static final List<String> ROOTS = List.of("/world0", "/world-1", "/world1");

    // Both 200 and 205 use the same water and shadow materials. Only 200
    // receives wave displacement. Their grid remainders are both zero.
    // Pin complete resolved programs together, including output directives,
    // branch conditions and image writes. Recheck before adding any variant.
    private static final Set<String> REVIEWED = Set.of(
            "0273c95456b6da678d8776b056c97972675f938b304f7d499b7d889834725f52", // defaults
            "33ee5940c2a19d64b517c524bce6330758687ea7db26a22e07bf3c4deed7c9ea", // Lab
            "d5bd75e06d397e12e759f99b91c9fd878dfcfa0ca1f9c29d2cd4fe155f2f4492", // Lab + POM
            "1b51440bbcdc8ade6119a8bda53279099f83a1ca4c058c749da2d5d0304acc9a"); // Lab + POM + grid

    private BslStationaryWater() {}

    static boolean matches(Set<String> roots, Function<String, String> source) {
        if (roots.size() != ROOTS.size() || !roots.containsAll(ROOTS)) return false;
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        for (String root : ROOTS) {
            for (String program : List.of("/gbuffers_water", "/shadow")) {
                if (ShaderSurfaceProfile.extraStage(root + program, source)) return false;
                for (String ext : List.of(".vsh", ".fsh")) {
                    String stage = source.apply(root + program + ext);
                    if (stage == null || stage.indexOf('\0') >= 0) return false;
                    digest.update(stage.replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8));
                    digest.update((byte) 0);
                }
            }
        }
        return REVIEWED.contains(HexFormat.of().formatHex(digest.digest()));
    }
}
