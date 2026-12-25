package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.CapitalOrientation;
import com.oliver.daedalon.block.CapitalBlock;
import net.minecraft.block.BlockState;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.util.math.Direction;

/** Immutable size and orientation transforms shared by every capital material. */
final class CapitalOrientationTransform implements RenderContext.QuadTransform {
    private static final CapitalOrientationTransform[][] CACHE = createCache();
    private static final CapitalOrientationTransform[] STANDALONE_DOUBLE =
            java.util.Arrays.stream(CapitalOrientation.values())
                    .map(turn -> new CapitalOrientationTransform(turn, CapitalBlock.Size.DOUBLE, 1, true))
                    .toArray(CapitalOrientationTransform[]::new);
    private final float cosine;
    private final float sine;
    private final float scale;
    private final float center;
    private final float top;
    private final boolean fitted;
    private final boolean doubleTextureWindow;

    private CapitalOrientationTransform(CapitalOrientation orientation, CapitalBlock.Size size) {
        this(orientation, size, 1.0F, false);
    }

    private CapitalOrientationTransform(CapitalOrientation orientation, CapitalBlock.Size size,
                                        float fitScale, boolean doubleTextureWindow) {
        cosine = orientation.cosine;
        sine = orientation.sine;
        top = size == CapitalBlock.Size.DOUBLE ? 2.0F : 1.0F;
        scale = top * fitScale;
        center = top * 0.5F;
        fitted = fitScale != 1.0F;
        this.doubleTextureWindow = doubleTextureWindow;
    }

    private static CapitalOrientationTransform[][] createCache() {
        CapitalOrientation[] values = CapitalOrientation.values();
        CapitalOrientationTransform[][] cache = new CapitalOrientationTransform[CapitalBlock.Size.values().length][values.length];
        for (CapitalBlock.Size size : CapitalBlock.Size.values())
            for (CapitalOrientation orientation : values)
                cache[size.ordinal()][orientation.ordinal()] = new CapitalOrientationTransform(orientation, size);
        return cache;
    }

    static CapitalOrientationTransform forState(CapitalBlock capital, BlockState state) {
        CapitalOrientation orientation = capital.orientation(state);
        CapitalBlock.Size size = state.get(CapitalBlock.SIZE);
        return forStandalone(orientation, size);
    }

    static CapitalOrientationTransform forStandalone(CapitalOrientation orientation, CapitalBlock.Size size) {
        return size == CapitalBlock.Size.DOUBLE ? STANDALONE_DOUBLE[orientation.ordinal()] : forSize(orientation, size);
    }

    static CapitalOrientationTransform forSize(CapitalOrientation orientation, CapitalBlock.Size size) {
        return orientation == CapitalOrientation.STRAIGHT && size == CapitalBlock.Size.STANDARD
                ? null : CACHE[size.ordinal()][orientation.ordinal()];
    }

    /** Additional fit is uniform about the existing top plane, so growth extends downwards.
     * Non-default transforms are used once while preparing a cached placed mesh. */
    static CapitalOrientationTransform forSize(CapitalOrientation orientation, CapitalBlock.Size size, float fitScale) {
        if (!Float.isFinite(fitScale) || fitScale <= 0) throw new IllegalArgumentException("Invalid capital fit scale");
        return fitScale == 1.0F ? forSize(orientation, size)
                : new CapitalOrientationTransform(orientation, size, fitScale, false);
    }

    static CapitalOrientationTransform forOrientation(CapitalOrientation orientation) {
        return orientation == CapitalOrientation.STRAIGHT ? null
                : CACHE[CapitalBlock.Size.STANDARD.ordinal()][orientation.ordinal()];
    }

    @Override
    public boolean transform(MutableQuadView quad) {
        for (int vertex = 0; vertex < 4; vertex++) {
            float x = quad.x(vertex) - 0.5F;
            float z = quad.z(vertex) - 0.5F;
            quad.pos(vertex, center + scale * (cosine * x - sine * z),
                    fitted ? top + (quad.y(vertex) - 1.0F) * scale : quad.y(vertex) * scale,
                    center + scale * (sine * x + cosine * z));
            // Standalone capitals sample a single tile at Standard size. Two
            // adjacent tiles fit the 12x6 sheet at every owner-cell phase.
            if (doubleTextureWindow) quad.uv(vertex, quad.u(vertex) * 2, quad.v(vertex) * 2);
            if (quad.hasNormal(vertex)) {
                float nx = quad.normalX(vertex), nz = quad.normalZ(vertex);
                quad.normal(vertex, cosine * nx - sine * nz, quad.normalY(vertex), sine * nx + cosine * nz);
            }
        }
        quad.cullFace(null);
        Direction face = quad.nominalFace();
        if (face != null) quad.nominalFace(Direction.getFacing(
                cosine * face.getOffsetX() - sine * face.getOffsetZ(), face.getOffsetY(),
                sine * face.getOffsetX() + cosine * face.getOffsetZ()));
        return true;
    }
}
