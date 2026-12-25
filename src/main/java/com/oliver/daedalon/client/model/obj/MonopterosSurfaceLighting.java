package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.MonopterosBlock.Diameter;
import com.oliver.daedalon.block.MonopterosLightOcclusion;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;

/** Keeps the two visible faces of the thin roof on their respective sides of the light barrier. */
final class MonopterosSurfaceLighting {
    enum Side { ALL, INSIDE, OUTSIDE }

    private MonopterosSurfaceLighting() { }

    static Side surface(Diameter diameter, QuadView quad) {
        var normal = quad.faceNormal();
        return surface(diameter, (quad.x(0) + quad.x(1) + quad.x(2) + quad.x(3)) * .25f,
                (quad.y(0) + quad.y(1) + quad.y(2) + quad.y(3)) * .25f,
                (quad.z(0) + quad.z(1) + quad.z(2) + quad.z(3)) * .25f, normal.x, normal.y, normal.z);
    }

    static Side surface(Diameter diameter, float x, float y, float z, float nx, float ny, float nz) {
        // The broad downward eave opens into the cavity. Above it, distinguish
        // the convex exterior and concave underside by their geometric normals.
        if (y < .15f * diameter.height && ny < -.25f) return Side.INSIDE;
        float radial = (x - .5f) * nx + (z - .5f) * nz;
        float vertical = Math.max(0, y - .34f * diameter.height) * ny;
        return radial + vertical < 0 ? Side.INSIDE : Side.OUTSIDE;
    }

    static boolean insideSample(Diameter diameter, int x, int y, int z) {
        // The cavity is open under the eave. Interior vertices may sample air just below it.
        return MonopterosLightOcclusion.inside(diameter, x + .5, Math.max(0, y + .5), z + .5);
    }
}
