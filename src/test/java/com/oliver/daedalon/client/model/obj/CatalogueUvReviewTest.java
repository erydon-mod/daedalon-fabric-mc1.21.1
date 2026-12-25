package com.oliver.daedalon.client.model.obj;

import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Run with gradlew test --tests '*CatalogueUvReviewTest'. Measurements use packaged meshes,
 * full-size fitted positions and square tile units before sprite filtering. Rigid turns,
 * translations and equal geometry/UV scaling preserve the stretch ratio. A chart boundary is
 * a review candidate, not necessarily a defect. Placed overrides are identified in the CSV.
 */
final class CatalogueUvReviewTest {
    private static final Path REPORT = Path.of("build/reports/uv-review/catalogue.csv");
    private static final double SMOOTH = Math.cos(Math.toRadians(5));
    private static final double FLAT = Math.cos(Math.toRadians(1));

    @Test void reviewPackagedSurfaces() throws Exception {
        var resources = MeshTestResources.packaged();
        var rows = new ArrayList<String>();
        var problems = new ArrayList<String>();
        rows.add("model,material,scope,triangles,zero_geometry,nonfinite,outside_window,collapsed_uv,"
                + "area_m2,median_tiles_m,p95_stretch,area_over4_pct,area_over10_pct,max_finite_stretch,"
                + "worst_finite_face,smooth_edges_5cm,jumps_quarter_tile,jump_length_m,jumps_within_1deg");
        int invalid = 0;
        try (var paths = Files.list(Path.of("src/main/resources/assets/daedalon/models/mesh"))) {
            for (var file : paths.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                for (var stats : measure(resources, name).values()) {
                    rows.add(stats.row());
                    invalid += stats.nonfinite;
                    boolean sculpture = name.startsWith("bust_") || name.startsWith("statue_") || name.endsWith("_statue");
                    boolean vessel = name.startsWith("finial_") || name.startsWith("urn_") || name.equals("fountain_pege");
                    boolean lantern = name.startsWith("lantern_");
                    // Allow up to 0.02% of a sculpted surface for tiny residuals at cuts.
                    if (stats.outside > 0 || (stats.collapsed > 0 && !name.endsWith("_frieze"))
                            || (vessel && stats.over4 > 0)
                            || (sculpture && stats.over4 > stats.area * .0002)
                            || (lantern && stats.over4 > stats.area * .000001)) {
                        problems.add(name + "/" + stats.material);
                    }
                }
            }
        }
        assertTrue(rows.size() > 1, "No packaged meshes found");
        Files.createDirectories(REPORT.getParent());
        Files.write(REPORT, rows);
        assertEquals(0, invalid, "Non-finite geometry or UVs. See " + REPORT);
        assertTrue(problems.isEmpty(), "Collapsed, out-of-window or stretched UVs: " + problems);
    }

    private static Map<String, Stats> measure(ResourceManager resources, String name) throws Exception {
        var id = new Identifier("daedalon", "models/mesh/" + name + ".json");
        var definition = ObjMeshDefinition.load(resources, id);
        var mesh = ObjMeshParser.parse(resources, definition);
        var positions = MeshTestResources.transformed(definition, mesh);
        boolean lantern = LanternMeshParts.isPath(definition.objId().getPath());
        var charts = lantern ? LanternUvCharts.bake(mesh, positions) : null;
        var layout = name.startsWith("urn_") ? WorldTexturePhase.urnSurface()
                : lantern || name.startsWith("capital_") || name.startsWith("glaux_")
                ? WorldTexturePhase.blockSurface() : WorldTexturePhase.detailedSurface();
        var mapper = new MeshTestResources.FaceMapper(definition, mesh, positions, layout);
        var groups = new TreeMap<String, Stats>();
        for (int i = 0; i < mesh.faces().size(); i++) {
            var face = mesh.faces().get(i);
            var stats = groups.computeIfAbsent(face.material(), material -> new Stats(name, material));
            var refs = face.vertices();
            var chart = lantern ? charts[i] : null;
            var mapped = chart == null ? mapper.read(face) : null;
            if (mapped == null && chart == null) {
                stats.zero += refs.size() - 2;
                continue;
            }
            float[] u = chart == null ? mapped.u() : new float[refs.size()];
            float[] v = chart == null ? mapped.v() : new float[refs.size()];
            var points = new Point[refs.size()];
            for (int j = 0; j < points.length; j++) {
                var p = positions.get(refs.get(j).positionIndex());
                if (chart != null) chart.project(p, u, v, j);
                double s = u[j] * layout.sourceColumns(), t = v[j] * layout.sourceRows();
                if (chart != null) {
                    // Identity pose at a common centre. Restore the metric span and signed world axes.
                    var pose = LanternMeshTransform.FULL_CHAIN;
                    var axis = chart.face();
                    s = LanternWorldUv.s(axis, BlockPos.ORIGIN, .5, .5) + pose.surfaceS(axis, u[j], v[j]);
                    t = LanternWorldUv.t(axis, BlockPos.ORIGIN, .5, .5) + pose.surfaceT(axis, u[j], v[j]);
                } else if (face.material().equals("flame")) {
                    t *= 2; // 64 x 128 artwork
                } else if (face.material().equals("bronze_handles")
                        && Float.isFinite(u[j]) && Float.isFinite(v[j])) {
                    s = DiotaHandleUv.sample(u[j], 16);
                    t = DiotaHandleUv.sample(v[j], 16);
                }
                boolean outside = u[j] < -1e-5 || u[j] > 1.00001 || v[j] < -1e-5 || v[j] > 1.00001;
                points[j] = new Point(p, s, t, outside);
            }
            for (int j = 2; j < points.length; j++) {
                stats.triangle(points[0], points[j - 1], points[j], face.objectName(), i + 1);
            }
        }
        return groups;
    }

    private record Point(ObjMeshData.Vec3 p, double s, double t, boolean outside) {
        boolean finite() { return p.isFinite() && Double.isFinite(s) && Double.isFinite(t); }
        Vector3d minus(Point a) { return new Vector3d(p.x(), p.y(), p.z()).sub(a.p.x(), a.p.y(), a.p.z()); }
    }

    private record Sample(double area, double stretch, double density) {}
    private record Edge(String object, ObjMeshData.Vec3 a, ObjMeshData.Vec3 b) {}
    private record Side(Point start, Point end, Vector3d normal) {}
    private static final class Join {
        Side first, second;
        int count;
    }

    private static final class Stats {
        final String model, material;
        final List<Sample> samples = new ArrayList<>();
        final Map<Edge, Join> joins = new HashMap<>();
        int zero, nonfinite, outside, collapsed, worstFace;
        double area, over4, over10, worst;

        Stats(String model, String material) {
            this.model = model;
            this.material = material;
        }

        void triangle(Point a, Point b, Point c, String object, int face) {
            if (!a.finite() || !b.finite() || !c.finite()) {
                nonfinite++;
                return;
            }
            if (a.outside || b.outside || c.outside) outside++;
            var ab = b.minus(a);
            var ac = c.minus(a);
            var normal = ab.cross(ac, new Vector3d());
            double twiceArea = normal.length();
            if (twiceArea <= 1e-12) {
                zero++;
                return;
            }
            // UV Jacobian in an orthonormal basis along AB and perpendicular to AB.
            double length = ab.length(), offset = ab.dot(ac) / length;
            double sx = (b.s - a.s) / length, tx = (b.t - a.t) / length;
            double sy = (c.s - a.s - sx * offset) * length / twiceArea;
            double ty = (c.t - a.t - tx * offset) * length / twiceArea;
            double trace = sx*sx + tx*tx + sy*sy + ty*ty;
            double det = Math.abs(sx*ty - sy*tx);
            double majorSquared = (trace + Math.sqrt(Math.max(0, trace*trace - 4*det*det))) * .5;
            // det is the product of the singular values. Keep collapsed mappings in area totals.
            double stretch = det > 0 ? majorSquared / det : Double.POSITIVE_INFINITY;
            if (det <= 1e-8 * Math.sqrt(majorSquared)) collapsed++;
            if (Double.isFinite(stretch) && stretch > worst) {
                worst = stretch;
                worstFace = face;
            }
            double weight = twiceArea * .5;
            samples.add(new Sample(weight, stretch, Math.sqrt(det)));
            area += weight;
            if (stretch > 4.0001) over4 += weight;
            if (stretch > 10.0001) over10 += weight;
            normal.div(twiceArea);
            edge(a, b, normal, object);
            edge(b, c, normal, object);
            edge(c, a, normal, object);
        }

        private void edge(Point a, Point b, Vector3d normal, String object) {
            if (a.minus(b).lengthSquared() < .05 * .05) return;
            // Join duplicated OBJ positions across UV islands, but never different assembly parts.
            int order = Float.compare(a.p.x(), b.p.x());
            if (order == 0) order = Float.compare(a.p.y(), b.p.y());
            if (order == 0) order = Float.compare(a.p.z(), b.p.z());
            Side side = order < 0 ? new Side(a, b, normal) : new Side(b, a, normal);
            var key = new Edge(object, side.start.p, side.end.p);
            var join = joins.computeIfAbsent(key, ignored -> new Join());
            if (++join.count == 1) join.first = side;
            else join.second = side;
        }

        private double quantile(ToDoubleFunction<Sample> metric, double fraction) {
            samples.sort(Comparator.comparingDouble(metric));
            double cumulative = 0;
            for (var sample : samples) {
                cumulative += sample.area;
                if (cumulative >= area * fraction) return metric.applyAsDouble(sample);
            }
            return 0;
        }

        private String scope() {
            if (model.startsWith("lantern_")) return switch (material) {
                case "glass" -> "authored panes with corrected rims";
                case "flame" -> "authored sprite";
                default -> "metric lantern charts before clipping";
            };
            if (model.endsWith("_frieze")) return "component bake only - placed reprojects";
            if (model.startsWith("capital_")) return "standalone - fitted carving reprojects";
            if (model.startsWith("glaux_")) return "uniform bronze";
            if (model.endsWith("_item") || model.endsWith("_medallion")) return "item";
            if (material.equals("bronze_handles")) return "fixed bronze on medium stone Diota";
            if (model.equals("basin_louterion") || model.equals("fountain_pege")) return "standard - large rebakes";
            if (model.equals("monument_obeliskos")) return "standard - large clips";
            return "full-size bake";
        }

        String row() {
            int smooth = 0, jumps = 0, flat = 0;
            double metres = 0;
            for (var join : joins.values()) {
                if (join.count != 2) continue;
                Side a = join.first, b = join.second;
                double dot = a.normal.dot(b.normal);
                if (dot < SMOOTH) continue;
                smooth++;
                // Five samples prevent a whole-repeat difference at just one endpoint hiding a fold.
                for (int i = 0; i <= 4; i++) {
                    double f = i * .25;
                    double du = (a.start.s - b.start.s) * (1 - f) + (a.end.s - b.end.s) * f;
                    double dv = (a.start.t - b.start.t) * (1 - f) + (a.end.t - b.end.t) * f;
                    if (Math.hypot(Math.IEEEremainder(du, 6), Math.IEEEremainder(dv, 6)) < .25) continue;
                    jumps++;
                    metres += a.start.minus(a.end).length();
                    if (dot >= FLAT) flat++;
                    break;
                }
            }
            return String.format(Locale.ROOT, "%s,%s,%s,%d,%d,%d,%d,%d,%.6f,%.4f,%.4f,%.4f,%.4f,%.4f,%d,%d,%d,%.5f,%d",
                    model, material.isEmpty() ? "(unnamed)" : material, scope(),
                    samples.size() + zero + nonfinite, zero, nonfinite, outside, collapsed, area,
                    quantile(Sample::density, .5), quantile(Sample::stretch, .95),
                    area > 0 ? 100 * over4 / area : 0, area > 0 ? 100 * over10 / area : 0,
                    worst, worstFace, smooth, jumps, metres, flat);
        }
    }
}
