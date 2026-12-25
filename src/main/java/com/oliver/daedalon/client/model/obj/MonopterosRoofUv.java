package com.oliver.daedalon.client.model.obj;

/** A continuous disc chart for the exposed curved roof of the three Monopteros meshes. */
final class MonopterosRoofUv {
    // The shell rises from the inner edge of the broad eave. Its ribs have distinct side faces.
    private static final double MIN_HEIGHT = .34;
    private static final double MAX_RADIUS = .895;
    private static final double SHELL_RADIUS = .88;
    private static final double EQUATOR = .35;
    private static final double SHELL_HEIGHT = .68;
    private static final double NORMAL_DOT = Math.cos(Math.toRadians(15));

    private final ObjMeshData.Bounds bounds;
    private final double centerX, centerZ, inverseHeight, inverseRadius, inverseSpan;

    MonopterosRoofUv(ObjMeshData.Bounds bounds, float span) {
        this.bounds = bounds;
        centerX = .5 * (bounds.minX() + bounds.maxX());
        centerZ = .5 * (bounds.minZ() + bounds.maxZ());
        inverseHeight = 1.0 / bounds.spanY();
        inverseRadius = 2.0 / bounds.spanX();
        inverseSpan = 1.0 / span;
    }

    boolean includes(ObjMeshData.Vec3 centroid, ObjMeshData.Vec3 normal) {
        double height = (centroid.y() - bounds.minY()) * inverseHeight;
        double x = (centroid.x() - centerX) * inverseRadius;
        double z = (centroid.z() - centerZ) * inverseRadius;
        if (height <= MIN_HEIGHT || x * x + z * z >= MAX_RADIUS * MAX_RADIUS) return false;
        // Select outward shell faces within 15 degrees of the measured rounded profile.
        // The underside, fascia and steep sides of the raised ribs retain their own grain.
        x /= SHELL_RADIUS;
        z /= SHELL_RADIUS;
        double y = (height - EQUATOR) / SHELL_HEIGHT;
        double dot = x * normal.x() + y * normal.y() + z * normal.z();
        return dot > 0 && dot * dot > NORMAL_DOT * NORMAL_DOT * (x * x + y * y + z * z);
    }

    void project(ObjMeshData.Vec3 p, float[] u, float[] v, int i) {
        double height = (p.y() - bounds.minY()) * inverseHeight;
        // Lambert equal-area disc factor for the normalized shell. Matching physical
        // projection spans keep the grain scale consistent across all three diameters.
        double radial = 1.10 / Math.sqrt(1 + (height - EQUATOR) / SHELL_HEIGHT);
        u[i] = (float) ((centerX - bounds.minX() + (p.x() - centerX) * radial) * inverseSpan);
        v[i] = (float) ((centerZ - bounds.minZ() + (p.z() - centerZ) * radial) * inverseSpan);
    }
}
