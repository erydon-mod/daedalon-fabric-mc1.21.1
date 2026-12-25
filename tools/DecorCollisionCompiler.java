import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Standalone Java 17 build tool. No Minecraft, renderer, native geometry or runtime OBJ dependency. */
public final class DecorCollisionCompiler {

    record Triangle(int a, int b, int c) {}
    record Model(List<double[]> vertices, Map<String,List<Triangle>> parts) {}

    private record Grid(int[] size, BitSet solid) {}

    public static void main(String[] args) throws IOException {
        int total = 0;
        try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(
                Files.newOutputStream(Path.of(args[2])))))) {
            out.writeInt(0x44435631);
            for (String row : Files.readAllLines(Path.of(args[1]))) {
                String[] fields = row.split("\t");
                String name = fields[0];
                Model model = read(Path.of(args[0], fields[1]), fields);
                for (var entry : model.parts.entrySet()) {
                    String key = entry.getKey();
                    // Only families with diagonal geometry need the separately rasterized 45° lattice.
                    boolean diagonal = isSculpture(name) || name.startsWith("capital_")
                            || name.startsWith("finial_") || name.startsWith("lantern_")
                            || name.startsWith("hedra_") || name.startsWith("exedra_");
                    for (int angle = 0; angle <= (diagonal ? 1 : 0); angle++) {
                        write(out, key, angle, angle * Math.PI / 4, model.vertices, entry.getValue(), collisionResolution(key));
                        total++;
                    }
                    if (name.startsWith("finial_")) {
                        write(out, key + "_shallow_left", 0, Math.atan(2), model.vertices, entry.getValue(), collisionResolution(key));
                        write(out, key + "_shallow_right", 0, -Math.atan(2), model.vertices, entry.getValue(), collisionResolution(key));
                        total += 2;
                    }
                }
            }
            out.writeUTF("");
        }
        System.out.println("Compiled " + total + " posed collision grids");
    }

    static Model read(Path path, String[] fields) throws IOException {
        String name = fields[0];
        var vertices = new ArrayList<double[]>();
        var parts = new TreeMap<String,List<Triangle>>();
        String group = "";
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("v ")) {
                    String[] xyz = line.trim().split("\\s+");
                    vertices.add(new double[]{Double.parseDouble(xyz[1]), Double.parseDouble(xyz[2]), Double.parseDouble(xyz[3])});
                } else if (line.startsWith("o ") || line.startsWith("g ")) {
                    group = line.substring(2).trim();
                } else if (line.startsWith("f ")) {
                    String key = name;
                    if (name.endsWith("_frieze") || name.equals("lantern_suspension")) key += "_" + group;
                    else if (name.startsWith("lantern_")) {
                        if (group.endsWith("_flame")) continue;
                        key += "_" + group.split("_", 2)[0];
                    }
                    var triangles = parts.computeIfAbsent(key, ignored -> new ArrayList<>());
                    String[] refs = line.substring(2).trim().split("\\s+");
                    int first = index(refs[0], vertices.size()), last = index(refs[1], vertices.size());
                    for (int i = 2; i < refs.length; i++) {
                        int next = index(refs[i], vertices.size());
                        triangles.add(new Triangle(first, last, next));
                        last = next;
                    }
                }
            }
        }
        double[][] limits = limits(vertices);
        double largest = Math.max(limits[1][0] - limits[0][0],
                Math.max(limits[1][1] - limits[0][1], limits[1][2] - limits[0][2]));
        boolean fit = Boolean.parseBoolean(fields[2]);
        for (double[] p : vertices) for (int i = 0; i < 3; i++) {
            double origin = i == 1 ? limits[0][i] : (limits[0][i] + limits[1][i]) * .5;
            double pos = fit ? (p[i] - origin) / largest : p[i];
            p[i] = pos * Double.parseDouble(fields[3+i]) + Double.parseDouble(fields[6+i])
                    + (fit && i != 1 ? .5 : 0);
        }
        return new Model(vertices, parts);
    }

    private static int index(String ref, int count) {
        int slash = ref.indexOf('/');
        int index = Integer.parseInt(slash < 0 ? ref : ref.substring(0, slash));
        return index < 0 ? count + index : index - 1;
    }

    private static double[][] limits(Collection<double[]> points) {
        var low = new double[]{Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        var high = new double[]{Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double[] p : points) for (int i=0; i<3; i++) {
            low[i] = Math.min(low[i], p[i]); high[i] = Math.max(high[i], p[i]);
        }
        return new double[][]{low,high};
    }

    private static int collisionResolution(String name) {
        // These sculptures share the same grid for picking, collision and the per-frame outline.
        if (name.equals("horse_standing_statue") || name.equals("horse_rearing_statue")) return 28;
        if (name.contains("byzantine_frieze") || name.endsWith("_panel")) return 96;
        if (name.startsWith("glaux_")) return 64;
        if (isSculpture(name)) return 48;
        // Deep relief and freestanding handles need finer cells than full-size monuments.
        if (name.contains("frieze") || name.contains("panel") || name.startsWith("urn_")) return 64;
        return 32;
    }

    static int collisionBoxBudget(String name) {
        if (isSculpture(name)) return 50;
        if (name.startsWith("plinth_")) return 50;
        if (name.startsWith("finial_")) return 30;
        if (name.startsWith("lantern_suspension_")) return name.contains("chain") ? 1 : 8;
        if (name.startsWith("lantern_")) return 30;
        return 0;
    }

    static boolean isSculpture(String name) {
        return name.startsWith("bust_") || name.startsWith("statue_") || name.endsWith("_statue");
    }

    private static void write(DataOutputStream out, String name, int angle, double yaw, List<double[]> source,
                              List<Triangle> triangles, int resolution) throws IOException {
        // Submeshes deliberately use only referenced vertices. A frieze file contains mutually exclusive corners.
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        Map<Integer,double[]> points = new HashMap<>();
        for (Triangle t : triangles) for (int i : new int[]{t.a,t.b,t.c}) {
            points.computeIfAbsent(i, key -> {
                double[] p=source.get(key);
                double x=p[0]-.5,z=p[2]-.5;
                return new double[]{x*cos-z*sin, p[1], x*sin+z*cos};
            });
        }
        double[][] limits=limits(points.values());
        for (int a=0; a<3; a++) {
            if(limits[1][a]-limits[0][a]<.00001) {
                // A visible single-sided cap needs finite thickness for vanilla's voxel ray test.
                if (name.contains("_frieze_")) {
                    double ownerMin = a == 1 ? 0 : -.5, ownerMax = ownerMin + 1;
                    limits[0][a]=Math.max(ownerMin,limits[0][a]-1.0/4096);
                    limits[1][a]=Math.min(ownerMax,limits[1][a]+1.0/4096);
                } else {
                    limits[0][a]-=1.0/4096; limits[1][a]+=1.0/4096;
                }
            }
        }
        int budget = collisionBoxBudget(name);
        Grid grid;
        if (isSculpture(name)) {
            Grid sourceGrid = rasterize(name, points, triangles, limits, resolution);
            boolean separateSupports = SculptureSupportCollision.appliesTo(name);
            BitSet overhang = angle == 0 ? diagonalOverhang(points.values(), limits, sourceGrid) : new BitSet();
            BitSet protectedAir = overhang;
            if (separateSupports) {
                protectedAir = SculptureSupportCollision.protectedSpace(name, angle, sourceGrid.size, sourceGrid.solid, limits);
                protectedAir.or(overhang);
            }
            var partitions = separateSupports
                    ? SculptureSupportCollision.partitions(name, sourceGrid.size, sourceGrid.solid, limits)
                    : List.of(sourceGrid.solid);
            java.util.function.Predicate<BitSet> preserves = separateSupports
                    ? SculptureSupportCollision.validator(name, angle, sourceGrid.size, sourceGrid.solid, limits)
                    : cells -> true;
            BitSet compact = SculptureCollision.compact(sourceGrid.size, partitions, protectedAir, overhang, budget, preserves);
            if (compact == null) throw new IOException("Could not retain sculpture clearances for " + name + "/" + angle);
            grid = new Grid(sourceGrid.size, compact);
        } else if (budget == 1) {
            // Individual links are too small to walk through; retain the thin pickable chain envelope.
            var solid = new BitSet(1);
            solid.set(0);
            grid = new Grid(new int[]{1, 1, 1}, solid);
        } else if (budget > 0) {
            grid = compactGrid(name, points, triangles, limits, budget);
        } else {
            grid = rasterize(name, points, triangles, limits, resolution);
        }
        if(grid.solid.isEmpty()) throw new IOException("Empty geometry "+name);
        out.writeUTF(name); out.writeByte(angle);
        for(int a=0;a<3;a++) {out.writeShort(grid.size[a]);out.writeDouble(limits[0][a]);out.writeDouble(limits[1][a]);}
        byte[] bits=grid.solid.toByteArray(); out.writeInt(bits.length);out.write(bits);
    }

    /** Give priority to empty corners that would otherwise widen the footprint in a diagonal placement. */
    private static BitSet diagonalOverhang(Collection<double[]> points, double[][] limits, Grid grid) {
        double[][] turned = limits(points.stream().map(p -> new double[]{p[0] - p[2], p[1], p[0] + p[2]}).toList());
        double margin = 2.0 / 32;
        int nx = grid.size[0], ny = grid.size[1], nz = grid.size[2];
        double dx = (limits[1][0] - limits[0][0]) / nx;
        double dz = (limits[1][2] - limits[0][2]) / nz;
        BitSet outside = new BitSet(nx * ny * nz);
        for (int x = 0; x < nx; x++) for (int z = 0; z < nz; z++) {
            double x0 = limits[0][0] + x * dx, z0 = limits[0][2] + z * dz;
            if (x0 - z0 - dz >= turned[0][0] - margin && x0 - z0 + dx <= turned[1][0] + margin
                    && x0 + z0 >= turned[0][2] - margin && x0 + z0 + dx + dz <= turned[1][2] + margin) continue;
            for (int y = 0; y < ny; y++) outside.set((x * ny + y) * nz + z);
        }
        outside.andNot(grid.solid);
        return outside;
    }

    private static Grid compactGrid(String name, Map<Integer, double[]> points, List<Triangle> triangles,
                                    double[][] limits, int budget) {
        // Bound the lattice as well as its merged boxes: Minecraft walks it each time it draws the outline.
        double longest = 0;
        for (int a = 0; a < 3; a++) longest = Math.max(longest, limits[1][a] - limits[0][a]);
        Grid best = null;
        double bestOccupiedFraction = Double.POSITIVE_INFINITY;
        for (int cells = budget == 8 ? 10 : 24; cells >= 1; cells--) {
            Grid candidate = rasterize(name, points, triangles, limits, cells / longest);
            double fraction = (double) candidate.solid.cardinality()
                    / (candidate.size[0] * candidate.size[1] * candidate.size[2]);
            // Every candidate covers the surface. Prefer the one occupying the least space around it.
            if (fraction < bestOccupiedFraction && withinBoxBudget(candidate, budget)) {
                best = candidate;
                bestOccupiedFraction = fraction;
            }
        }
        return best;
    }

    private static Grid rasterize(String name, Map<Integer, double[]> points, List<Triangle> triangles,
                                  double[][] limits, double resolution) {
        int[] size = new int[3];
        for (int a = 0; a < 3; a++) {
            size[a] = Math.max(1, Math.min(160, (int) Math.ceil((limits[1][a] - limits[0][a]) * resolution - 1.e-7)));
        }
        var scaled = new HashMap<Integer, double[]>(points.size());
        points.forEach((key, point) -> scaled.put(key, point.clone()));
        for(double[] p:scaled.values()) for(int a=0;a<3;a++) {
            p[a]=(p[a]-limits[0][a])*size[a]/(limits[1][a]-limits[0][a]);
        }
        int nx=size[0],ny=size[1],nz=size[2];
        BitSet solid=new BitSet(nx*ny*nz);
        for(Triangle t:triangles) mark(solid, size, scaled.get(t.a),scaled.get(t.b),scaled.get(t.c));
        if (name.equals("glaux_body_lower")) sealHorizontalCut(solid, nx, ny, nz, ny - 1);
        if (name.equals("glaux_body_upper")) sealHorizontalCut(solid, nx, ny, nz, 0);
        fillInterior(solid,nx,ny,nz);
        return new Grid(size, solid);
    }

    private static boolean withinBoxBudget(Grid grid, int budget) {
        return withinBoxBudget(grid.size, grid.solid, budget);
    }

    static boolean withinBoxBudget(int[] size, BitSet solid, int budget) {
        int nx = size[0], ny = size[1], nz = size[2];
        BitSet oriented = solid;
        for (int turn = 0; turn < 4; turn++) {
            if (!withinBoxBudget(oriented, nx, ny, nz, budget)) return false;
            if (turn == 3) break;
            var rotated = new BitSet(nx * ny * nz);
            for (int i = oriented.nextSetBit(0); i >= 0; i = oriented.nextSetBit(i + 1)) {
                int x = i / (ny * nz), y = i / nz % ny, z = i % nz;
                rotated.set(((nz - 1 - z) * ny + y) * nx + x);
            }
            oriented = rotated;
            int oldX = nx;
            nx = nz;
            nz = oldX;
        }
        return true;
    }

    /** Match Minecraft's merged bounding boxes: grow Z runs along X, then along Y. */
    private static boolean withinBoxBudget(BitSet solid, int nx, int ny, int nz, int budget) {
        var remaining = (BitSet) solid.clone();
        for (int y = 0; y < ny; y++) for (int x = 0; x < nx; x++) {
            int row = (x * ny + y) * nz;
            for (int first = remaining.nextSetBit(row); first >= 0 && first < row + nz;
                 first = remaining.nextSetBit(first)) {
                if (--budget < 0) return false;
                int from = first - row, to = Math.min(nz, remaining.nextClearBit(first) - row);
                int endX = x + 1;
                while (endX < nx && coversRows(remaining, endX, endX + 1, y, ny, nz, from, to)) endX++;
                int endY = y + 1;
                while (endY < ny && coversRows(remaining, x, endX, endY, ny, nz, from, to)) endY++;
                for (int bx = x; bx < endX; bx++) for (int by = y; by < endY; by++) {
                    int base = (bx * ny + by) * nz;
                    remaining.clear(base + from, base + to);
                }
            }
        }
        return true;
    }

    private static boolean coversRows(BitSet solid, int startX, int endX, int y, int ny, int nz, int from, int to) {
        for (int x = startX; x < endX; x++) {
            int base = (x * ny + y) * nz;
            if (solid.nextClearBit(base + from) < base + to) return false;
        }
        return true;
    }

    /** Triangle/cell separating-axis test in unit voxel coordinates. Each surface voxel intersects a rendered triangle. */
    private static void mark(BitSet solid,int[] size,double[] a,double[] b,double[] c) {
        int[] min=new int[3],max=new int[3];
        for(int i=0;i<3;i++) {
            min[i]=clamp((int)Math.floor(Math.min(a[i],Math.min(b[i],c[i]))),size[i]);
            max[i]=clamp((int)Math.floor(Math.max(a[i],Math.max(b[i],c[i]))),size[i]);
        }
        double[][] axes=new double[10][5];
        double[][] e={minus(b,a),minus(c,b),minus(a,c)};
        int count=0;
        for(double[] edge:e) {
            count=axis(axes,count,0,edge[2],-edge[1],a,b,c);
            count=axis(axes,count,-edge[2],0,edge[0],a,b,c);
            count=axis(axes,count,edge[1],-edge[0],0,a,b,c);
        }
        count=axis(axes,count,e[0][1]*e[1][2]-e[0][2]*e[1][1],e[0][2]*e[1][0]-e[0][0]*e[1][2],
                e[0][0]*e[1][1]-e[0][1]*e[1][0],a,b,c);
        for(int x=min[0];x<=max[0];x++) for(int y=min[1];y<=max[1];y++) for(int z=min[2];z<=max[2];z++) {
            int index=(x*size[1]+y)*size[2]+z;
            if(solid.get(index)) continue;
            boolean intersects=true;
            for(int i=0;i<count;i++) {
                double[] q=axes[i];
                double center=q[0]*(x+.5)+q[1]*(y+.5)+q[2]*(z+.5);
                if(center<q[3] || center>q[4]) {intersects=false;break;}
            }
            if(intersects) solid.set(index);
        }
    }

    private static int clamp(int coordinate,int count) {return Math.max(0,Math.min(count-1,coordinate));}
    private static double[] minus(double[] a,double[] b) {return new double[]{a[0]-b[0],a[1]-b[1],a[2]-b[2]};}
    private static int axis(double[][] axes,int count,double x,double y,double z,double[] a,double[] b,double[] c) {
        double radius=(Math.abs(x)+Math.abs(y)+Math.abs(z))*.5;
        if(radius<1.e-12) return count;
        double p=x*a[0]+y*a[1]+z*a[2],q=x*b[0]+y*b[1]+z*b[2],r=x*c[0]+y*c[1]+z*c[2];
        double[] axis=axes[count];
        axis[0]=x;axis[1]=y;axis[2]=z;
        axis[3]=Math.min(p,Math.min(q,r))-radius-1.e-8;
        axis[4]=Math.max(p,Math.max(q,r))+radius+1.e-8;
        return count+1;
    }

    /** The rendered owl body is cut across two cells. Rejoin only the closed cross-sections at that cut. */
    private static void sealHorizontalCut(BitSet solid, int nx, int ny, int nz, int layer) {
        BitSet visited=new BitSet(nx*nz);
        int[] queue=new int[nx*nz];
        int tail=0;
        for (int x=0;x<nx;x++) for(int z=0;z<nz;z++) {
            int i=x*nz+z;
            if(solid.get((x*ny+layer)*nz+z)) visited.set(i);
            else if(x==0 || z==0 || x==nx-1 || z==nz-1) tail=visit(i,tail,queue,visited);
        }
        for(int head=0;head<tail;head++) {
            int i=queue[head], x=i/nz, z=i%nz;
            if(x>0) tail=visit(i-nz,tail,queue,visited);
            if(x+1<nx) tail=visit(i+nz,tail,queue,visited);
            if(z>0) tail=visit(i-1,tail,queue,visited);
            if(z+1<nz) tail=visit(i+1,tail,queue,visited);
        }
        for(int i=visited.nextClearBit(0);i<nx*nz;i=visited.nextClearBit(i+1))
            solid.set(((i/nz)*ny+layer)*nz+(i%nz));
    }

    /** Fill watertight solids. Exterior-reachable openings, handles, legs and bowl interiors stay empty. */
    private static void fillInterior(BitSet solid,int nx,int ny,int nz) {
        int count=nx*ny*nz;
        BitSet visited=(BitSet)solid.clone();
        int[] queue=new int[count];
        int tail=0;
        for(int x=0;x<nx;x++) for(int y=0;y<ny;y++) for(int z=0;z<nz;z++) {
            if(x!=0 && x!=nx-1 && y!=0 && y!=ny-1 && z!=0 && z!=nz-1) continue;
            int i=(x*ny+y)*nz+z;
            if(!visited.get(i)) {visited.set(i);queue[tail++]=i;}
        }
        int yz=ny*nz;
        for(int head=0;head<tail;head++) {
            int i=queue[head],z=i%nz,y=i/nz%ny,x=i/yz;
            if(x>0) tail=visit(i-yz,tail,queue,visited);
            if(x+1<nx) tail=visit(i+yz,tail,queue,visited);
            if(y>0) tail=visit(i-nz,tail,queue,visited);
            if(y+1<ny) tail=visit(i+nz,tail,queue,visited);
            if(z>0) tail=visit(i-1,tail,queue,visited);
            if(z+1<nz) tail=visit(i+1,tail,queue,visited);
        }
        visited.flip(0,count); solid.or(visited);
    }
    private static int visit(int i,int tail,int[] queue,BitSet visited) {
        if(!visited.get(i)){visited.set(i);queue[tail++]=i;}
        return tail;
    }
}
