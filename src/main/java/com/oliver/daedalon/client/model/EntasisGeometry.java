package com.oliver.daedalon.client.model;

import com.oliver.daedalon.block.EntasisProfile;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/** Builds one local section of a reeded column, with matching rings on shared edges. */
final class EntasisGeometry {
    private static final int REEDS = 16;
    private static final int SEGMENTS = REEDS * 6;
    private static final double REED_DEPTH = .8125 / 16;
    private static final double BASE_REED_START = EntasisProfile.MOULDING_TOP;
    private static final double BASE_REED_END = BASE_REED_START + .125;
    private static final double TOP_REED_FADE = .75;
    private static final Direction[] SIDE_DIRECTIONS = new Direction[SEGMENTS];
    private static final double[] COSINES = new double[SEGMENTS];
    private static final double[] SINES = new double[SEGMENTS];

    static {
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = i * 2 * Math.PI / SEGMENTS - Math.PI / 2;
            COSINES[i] = Math.cos(angle);
            SINES[i] = Math.sin(angle);
            double middle = angle + Math.PI / SEGMENTS;
            SIDE_DIRECTIONS[i] = Direction.getFacing(Math.cos(middle), 0, Math.sin(middle));
        }
    }

    private EntasisGeometry() { }

    static List<Face> build(int slice, boolean base) {
        boolean top = EntasisProfile.isTop(slice);
        List<Face> faces = new ArrayList<>();
        if (base) addPlinth(faces);

        Vertex[] previous = null;
        if (base) {
            var moulding = EntasisProfile.MOULDING;
            for (int i = 0; i < moulding.size(); i++) {
                var ring = moulding.get(i);
                // Estimate the fillet tangent using its neighbouring authored rings.
                var lower = moulding.get(Math.max(0, i - 1));
                var upper = moulding.get(Math.min(moulding.size() - 1, i + 1));
                double slope = i == moulding.size() - 1 ? 0
                        : (upper.radius() - lower.radius()) / (upper.height() - lower.height());
                var vertices = ring(ring.height(),
                        EntasisProfile.radius(slice, ring.height()) + ring.radius() - EntasisProfile.FULL_RADIUS,
                        EntasisProfile.radiusSlope(slice, ring.height()) + slope, 0, 0);
                if (previous != null) join(faces, previous, vertices);
                previous = vertices;
            }
        } else {
            previous = shaftRing(slice, 0, false, top);
        }

        double[] heights = top ? new double[]{.5, TOP_REED_FADE, .875, 1}
                : slice == EntasisProfile.STRAIGHT ? new double[]{1} : new double[]{.5, 1};
        if (base) {
            Vertex[] vertices = shaftRing(slice, (BASE_REED_START + BASE_REED_END) / 2, true, top);
            join(faces, previous, vertices);
            previous = vertices;
            vertices = shaftRing(slice, BASE_REED_END, true, top);
            join(faces, previous, vertices);
            previous = vertices;
        }
        for (double height : heights) {
            Vertex[] vertices = shaftRing(slice, height, base, top);
            join(faces, previous, vertices);
            previous = vertices;
        }
        if (top) cap(faces, previous);
        return List.copyOf(faces);
    }

    private static Vertex[] shaftRing(int slice, double y, boolean base, boolean top) {
        double strength = 1;
        double strengthSlope = 0;
        if (base && y < BASE_REED_END) {
            double progress = (y - BASE_REED_START) / (BASE_REED_END - BASE_REED_START);
            strength = smoothStep(progress);
            strengthSlope = 6 * progress * (1 - progress) / (BASE_REED_END - BASE_REED_START);
        } else if (top && y > TOP_REED_FADE) {
            double progress = (1 - y) / (1 - TOP_REED_FADE);
            strength = smoothStep(progress);
            strengthSlope = -6 * progress * (1 - progress) / (1 - TOP_REED_FADE);
        }
        return ring(y, EntasisProfile.radius(slice, y), EntasisProfile.radiusSlope(slice, y), strength, strengthSlope);
    }

    private static double smoothStep(double progress) {
        return progress * progress * (3 - 2 * progress);
    }

    private static Vertex[] ring(double y, double radius, double slope, double reedStrength, double reedSlope) {
        Vertex[] result = new Vertex[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            int ray = i % SEGMENTS;
            double wave = ray * 2 * Math.PI * REEDS / SEGMENTS;
            // A rounded, raised crest with broader recessed channels on either side.
            double crest = (1 + Math.cos(wave)) * .5;
            double valley = 1 - crest * crest;
            double r = radius - REED_DEPTH * reedStrength * valley;
            double radialSlope = slope - REED_DEPTH * reedSlope * valley;
            double circumferentialSlope = -REED_DEPTH * reedStrength * REEDS * crest * Math.sin(wave) / r;
            double cosine = COSINES[ray], sine = SINES[ray];
            result[i] = vertex(.5 + r * cosine, y, .5 + r * sine, i * 3.0 / SEGMENTS, 1 - y,
                    cosine + circumferentialSlope * sine, -radialSlope, sine - circumferentialSlope * cosine);
        }
        return result;
    }

    private static void join(List<Face> faces, Vertex[] lower, Vertex[] upper) {
        for (int i = 0; i < SEGMENTS; i++) {
            faces.add(new Face(lower[i], upper[i], upper[i + 1], lower[i + 1], SIDE_DIRECTIONS[i]));
        }
    }

    private static void cap(List<Face> faces, Vertex[] edge) {
        Vertex centre = planar(.5, 1, .5, Direction.UP);
        for (int i = 0; i < SEGMENTS; i += 2) {
            faces.add(new Face(centre, planar(edge[i + 2].x(), 1, edge[i + 2].z(), Direction.UP),
                    planar(edge[i + 1].x(), 1, edge[i + 1].z(), Direction.UP),
                    planar(edge[i].x(), 1, edge[i].z(), Direction.UP), Direction.UP));
        }
    }

    private static void addPlinth(List<Face> faces) {
        double lo = .5 - EntasisProfile.PLINTH_HALF_WIDTH;
        double hi = .5 + EntasisProfile.PLINTH_HALF_WIDTH;
        double h = EntasisProfile.PLINTH_HEIGHT;
        addPlane(faces, Direction.DOWN, lo, 0, lo, hi, 0, lo, hi, 0, hi, lo, 0, hi);
        addPlane(faces, Direction.UP, lo, h, hi, hi, h, hi, hi, h, lo, lo, h, lo);
        addPlane(faces, Direction.EAST, hi, 0, lo, hi, h, lo, hi, h, hi, hi, 0, hi);
        addPlane(faces, Direction.WEST, lo, 0, hi, lo, h, hi, lo, h, lo, lo, 0, lo);
        addPlane(faces, Direction.NORTH, lo, 0, lo, lo, h, lo, hi, h, lo, hi, 0, lo);
        addPlane(faces, Direction.SOUTH, hi, 0, hi, hi, h, hi, lo, h, hi, lo, 0, hi);
    }

    private static void addPlane(List<Face> faces, Direction direction, double... positions) {
        faces.add(new Face(planar(positions[0], positions[1], positions[2], direction),
                planar(positions[3], positions[4], positions[5], direction),
                planar(positions[6], positions[7], positions[8], direction),
                planar(positions[9], positions[10], positions[11], direction), direction));
    }

    private static Vertex planar(double x, double y, double z, Direction direction) {
        double u = switch (direction) {
            case NORTH -> 1 - x;
            case EAST -> 1 - z;
            case WEST -> z;
            default -> x;
        };
        double v = direction.getAxis().isHorizontal() ? 1 - y : z;
        return vertex(x, y, z, u, v, direction.getOffsetX(), direction.getOffsetY(), direction.getOffsetZ());
    }

    private static Vertex vertex(double x, double y, double z, double u, double v, double nx, double ny, double nz) {
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        return new Vertex((float) x, (float) y, (float) z, (float) u, (float) v,
                (float) (nx / length), (float) (ny / length), (float) (nz / length));
    }

    record Face(Vertex a, Vertex b, Vertex c, Vertex d, Direction direction) { }

    record Vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz) { }
}
