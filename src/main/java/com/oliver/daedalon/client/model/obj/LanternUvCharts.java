package com.oliver.daedalon.client.model.obj;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.util.math.Direction;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Unfold each connected, nearly flat patch once, before sharing the mesh across finishes. */
final class LanternUvCharts {
    // The suspension includes a recessed canopy and a last link just beyond one metre.
    // Keep display UVs inside one sprite. Placement restores the exact metric span.
    static final double SPAN = 8.0 / 7.0;
    private static final double MIN_DOT = Math.cos(Math.toRadians(15));
    private static final double GROW_DOT = Math.cos(Math.toRadians(14.5));
    private static final double SAME_PLANE = Math.cos(Math.toRadians(.1));

    private LanternUvCharts() {}

    record Chart(Direction face, double nx, double ny, double nz, double anchor) {
        void project(ObjMeshData.Vec3 p, float[] u, float[] v, int i) {
            double x = p.x() - .5, y = p.y() - .5, z = p.z() - .5;
            // Rotate the chart normal onto its box face. This is a rigid rotation
            // in the slope direction, so a diagonal course keeps its true length.
            double depth = x * face.getOffsetX() + y * face.getOffsetY() + z * face.getOffsetZ();
            double cosine = nx * face.getOffsetX() + ny * face.getOffsetY() + nz * face.getOffsetZ();
            double delta = (anchor - depth - nx * x - ny * y - nz * z) / (1 + cosine);
            x += nx * delta;
            y += ny * delta;
            z += nz * delta;
            u[i] = (float) (.5 + switch (face) {
                case NORTH -> -x;
                case EAST -> -z;
                case WEST -> z;
                default -> x;
            } / SPAN);
            v[i] = (float) (.5 + switch (face) {
                case UP -> z;
                case DOWN -> -z;
                default -> -y;
            } / SPAN);
        }
    }

    static Chart[] bake(ObjMeshData mesh, List<ObjMeshData.Vec3> positions) {
        int count = mesh.faces().size();
        Chart[] result = new Chart[count];
        Vector3d[] normals = new Vector3d[count];
        int[] neighbours = new int[3 * count];
        Arrays.fill(neighbours, -1);
        var edges = new Long2IntOpenHashMap(count * 2);
        edges.defaultReturnValue(-1);
        Integer[] seeds = new Integer[count];
        int used = 0;
        for (int i = 0; i < count; i++) {
            var face = mesh.faces().get(i);
            if (face.material().equals("glass") || face.material().equals("flame")) continue;
            var refs = face.vertices();
            var a = positions.get(refs.get(0).positionIndex());
            var b = positions.get(refs.get(1).positionIndex());
            var c = positions.get(refs.get(2).positionIndex());
            normals[i] = new Vector3d(b.x() - a.x(), b.y() - a.y(), b.z() - a.z())
                    .cross(c.x() - a.x(), c.y() - a.y(), c.z() - a.z());
            seeds[used++] = i;
            if (!face.isTriangle()) continue;
            for (int j = 0; j < 3; j++) {
                int p = refs.get(j).positionIndex(), q = refs.get((j + 1) % 3).positionIndex();
                long key = ((long) Math.min(p, q) << 32) | Math.max(p, q);
                int index = i * 3 + j;
                int other = edges.put(key, index);
                if (other >= 0 && face.objectName().equals(mesh.faces().get(other / 3).objectName())) {
                    neighbours[index] = other / 3;
                    neighbours[other] = i;
                }
            }
        }

        // Start at the broadest surfaces. Keep the exact box axes of flat
        // courses even if an adjoining sloped triangle is larger.
        Arrays.sort(seeds, 0, used, Comparator.comparingDouble(i -> -normals[i].lengthSquared()));
        for (Vector3d normal : normals) {
            if (normal == null) continue;
            if (normal.lengthSquared() == 0) normal.set(0, 1, 0);
            else normal.normalize();
        }
        int[] queue = new int[used];
        boolean[] assigned = new boolean[count];
        for (int k = 0; k < used; k++) {
            int seed = seeds[k];
            if (assigned[seed]) continue;
            Vector3d n = normals[seed];
            Direction axis = axis(n);
            boolean flat = cardinal(n);
            if (flat) {
                n.set(axis.getOffsetX(), axis.getOffsetY(), axis.getOffsetZ());
            }
            double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
            int tail = 1;
            queue[0] = seed;
            assigned[seed] = true;
            for (int head = 0; head < tail; head++) {
                int index = queue[head];
                for (var ref : mesh.faces().get(index).vertices()) {
                    var p = positions.get(ref.positionIndex());
                    double depth = (n.x + axis.getOffsetX()) * (p.x() - .5)
                            + (n.y + axis.getOffsetY()) * (p.y() - .5)
                            + (n.z + axis.getOffsetZ()) * (p.z() - .5);
                    min = Math.min(min, depth);
                    max = Math.max(max, depth);
                }
                for (int j = 0; j < 3; j++) {
                    int next = neighbours[3 * index + j];
                    // Measure against the seed, so a curved band cannot roll past 15°.
                    if (next < 0 || assigned[next]) continue;
                    // Keep a small margin for completing a nearly planar pair. Several
                    // Byzantine mouldings straddle exactly 15° after OBJ rounding.
                    double dot = n.dot(normals[next]);
                    if (dot < MIN_DOT || (dot < GROW_DOT && normals[index].dot(normals[next]) < SAME_PLANE)) continue;
                    if (!flat && cardinal(normals[next])) continue;
                    assigned[next] = true;
                    queue[tail++] = next;
                }
            }
            Chart chart = new Chart(axis, n.x, n.y, n.z, (min + max) * .5);
            for (int j = 0; j < tail; j++) result[queue[j]] = chart;
        }
        return result;
    }

    private static boolean cardinal(Vector3d n) {
        return Math.max(Math.abs(n.x), Math.max(Math.abs(n.y), Math.abs(n.z))) > .9999;
    }

    private static Direction axis(Vector3d n) {
        double x = Math.abs(n.x), y = Math.abs(n.y), z = Math.abs(n.z);
        // Give almost exactly 45° mouldings a stable orientation.
        if (y >= Math.max(x, z) - .002) return n.y >= 0 ? Direction.UP : Direction.DOWN;
        if (x >= z - .002) return n.x >= 0 ? Direction.EAST : Direction.WEST;
        return n.z >= 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
