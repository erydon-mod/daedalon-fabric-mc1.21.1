import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Independent ray/triangle oracle for the packed grids: all models, all distinct baked poses, six faces. */
public final class DecorCollisionAudit {
    private static final int RAYS = 25;
    private record Grid(int[] n, double[] low, double[] high, BitSet cells) {}
    private static final class Counts {
        long rays, hits, missed, extra;
        final long[] error = new long[1002];
        void merge(Counts c) {
            rays+=c.rays; hits+=c.hits; missed+=c.missed; extra+=c.extra;
            for(int i=0;i<error.length;i++)error[i]+=c.error[i];
        }
        double percentile(double q) {
            long target=(long)Math.ceil(q*(hits-missed)), sum=0;
            for(int i=0;i<error.length;i++) if((sum+=error[i])>=target)return i*.001;
            return Double.NaN;
        }
    }
    public static void main(String[] args) throws IOException {
        var grids=read(Path.of(args[2]));
        Counts total=new Counts();
        Counts detailed=new Counts();
        Counts compact=new Counts();
        Counts sculptures=new Counts();
        int profiles = grids.size();
        List<double[]> owlVertices = new ArrayList<>();
        List<DecorCollisionCompiler.Triangle> owlFaces = new ArrayList<>();
        List<Grid> owlShapes = new ArrayList<>();
        try(var out=Files.newBufferedWriter(Path.of(args[3]))) {
            out.write("source,pose,rays,triangle_hits,missed_hits,extra_hits,p50_depth_blocks,p95_depth_blocks,p99_depth_blocks\n");
            for(String line:Files.readAllLines(Path.of(args[1]))) {
                String[] fields=line.split("\t");
                var model=DecorCollisionCompiler.read(Path.of(args[0],fields[1]),fields);
                for(var part:model.parts().entrySet()) {
                    String key=part.getKey();
                    for(String suffix:new String[]{"", "/45", "_shallow_left", "_shallow_right"}) {
                        Grid grid=grids.remove(key+suffix);
                        if(grid==null) continue;
                        double yaw=switch(suffix){case "/45"->Math.PI/4;case "_shallow_left"->Math.atan(2);case "_shallow_right"->-Math.atan(2);default->0;};
                        Counts c=measure(model.vertices(),part.getValue(),grid,List.of(grid),yaw);
                        if (key.startsWith("glaux_")) {
                            double shift = key.equals("glaux_body_lower") ? 0 : 1;
                            int base = owlVertices.size();
                            for (double[] v : model.vertices()) owlVertices.add(new double[]{v[0],v[1]+shift,v[2]});
                            for (var t : part.getValue()) owlFaces.add(new DecorCollisionCompiler.Triangle(
                                    base+t.a(),base+t.b(),base+t.c()));
                            double[] low=grid.low.clone(), high=grid.high.clone();
                            low[1]+=shift; high[1]+=shift;
                            owlShapes.add(new Grid(grid.n,low,high,grid.cells));
                        }
                        out.write(String.format(Locale.ROOT,"%s,%s,%d,%d,%d,%d,%.3f,%.3f,%.3f%n",key,
                                suffix.isEmpty()?"0":suffix,c.rays,c.hits,c.missed,c.extra,c.percentile(.50),c.percentile(.95),c.percentile(.99)));
                        total.merge(c);
                        int budget=DecorCollisionCompiler.collisionBoxBudget(key);
                        if (DecorCollisionCompiler.isSculpture(key)) {
                            sculptures.merge(c);
                            if (!DecorCollisionCompiler.withinBoxBudget(grid.n, grid.cells, budget)) {
                                throw new AssertionError("Sculpture box budget exceeded: " + key + suffix);
                            }
                        } else if (budget>1) compact.merge(c);
                        else if (budget==0) detailed.merge(c);
                    }
                }
            }
            // Component-only probes look directly into the owl's internal body cut.
            // Measure the visible neutral assembly separately, in its two-cell owner coordinates.
            if (owlShapes.size()!=3) throw new AssertionError("Missing Glaux components");
            double[] low=owlShapes.get(0).low.clone(), high=owlShapes.get(0).high.clone();
            for (Grid part:owlShapes) for(int a=0;a<3;a++) {
                low[a]=Math.min(low[a],part.low[a]); high[a]=Math.max(high[a],part.high[a]);
            }
            Counts owl=measure(owlVertices,owlFaces,new Grid(null,low,high,null),owlShapes,0);
            out.write(String.format(Locale.ROOT,"glaux_assembled,neutral,%d,%d,%d,%d,%.3f,%.3f,%.3f%n",
                    owl.rays,owl.hits,owl.missed,owl.extra,owl.percentile(.5),owl.percentile(.95),owl.percentile(.99)));
            if(owl.missed!=0 || owl.percentile(.95)>.12) throw new AssertionError("Glaux assembled mesh fit");
        }
        if(!grids.isEmpty())throw new AssertionError("Unaudited grid "+grids.keySet());
        System.out.printf(Locale.ROOT,"%,d rays; %,d triangle hits; %,d missed, %,d extra; depth error p50 %.3f, p95 %.3f, p99 %.3f blocks%n",
                total.rays,total.hits,total.missed,total.extra,total.percentile(.5),total.percentile(.95),total.percentile(.99));
        String summary=String.format(Locale.ROOT,
                "{%n  \"posed_source_grids\": %d,%n  \"rays\": %d,%n  \"triangle_hits\": %d,%n  \"missed_hits\": %d,%n  \"extra_grazing_hits\": %d,%n"
                + "  \"absolute_depth_error_blocks\": {\"p50\": %.3f, \"p95\": %.3f, \"p99\": %.3f}%n}%n",
                profiles,total.rays,total.hits,total.missed,total.extra,total.percentile(.5),total.percentile(.95),total.percentile(.99));
        Files.writeString(Path.of(args[3]).resolveSibling("decor-collision-summary.json"),summary);
        if(total.missed!=0 || detailed.extra>detailed.rays*.05 || detailed.percentile(.95)>.10)
            throw new AssertionError("Detailed collision fit regression");
        // Compact props deliberately include more space around small carvings. Thin chain envelopes
        // keep their physical width, so individual link holes are covered by the runtime clearance tests.
        System.out.printf(Locale.ROOT,"Compact bodies and canopies: %.1f%% extra rays; depth error p95 %.3f blocks%n",
                100.0*compact.extra/compact.rays,compact.percentile(.95));
        if(compact.extra>compact.rays*.20 || compact.percentile(.95)>.55)
            throw new AssertionError("Compact collision fit regression");
        System.out.printf(Locale.ROOT,"Sculptures: %.1f%% extra rays; depth error p50 %.3f, p95 %.3f blocks%n",
                100.0*sculptures.extra/sculptures.rays,sculptures.percentile(.50),sculptures.percentile(.95));
        if (sculptures.extra>sculptures.rays*.13 || sculptures.percentile(.50)>.18 || sculptures.percentile(.95)>.70)
            throw new AssertionError("Sculpture collision fit regression");
    }

    private static Map<String,Grid> read(Path path) throws IOException {
        Map<String,Grid> grids=new HashMap<>();
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))))) {
            if(in.readInt()!=0x44435631)throw new IOException("Unknown grid");
            for(String key;!(key=in.readUTF()).isEmpty();) {
                if(in.readUnsignedByte()!=0)key+="/45";
                int[] n=new int[3];double[] low=new double[3],high=new double[3];
                for(int i=0;i<3;i++){n[i]=in.readUnsignedShort();low[i]=in.readDouble();high[i]=in.readDouble();}
                grids.put(key,new Grid(n,low,high,BitSet.valueOf(in.readNBytes(in.readInt()))));
            }
        }
        return grids;
    }

    private static Counts measure(List<double[]> source,List<DecorCollisionCompiler.Triangle> faces,Grid g,List<Grid> pieces,double yaw) {
        Counts counts=new Counts();
        double co=Math.cos(yaw),si=Math.sin(yaw);
        double[][] p=new double[source.size()][];
        for(int i=0;i<p.length;i++) {
            double[] v=source.get(i);
            p[i]=new double[]{co*(v[0]-.5)-si*(v[2]-.5),v[1],si*(v[0]-.5)+co*(v[2]-.5)};
        }
        for(int axis=0;axis<3;axis++) {
            int u=(axis+1)%3,v=(axis+2)%3;
            // Infinitely thin authored caps only have two hittable faces. Their physical epsilon is intentionally finite.
            if(g.high[u]-g.low[u]<.001 || g.high[v]-g.low[v]<.001) continue;
            double[][] depth=new double[2][RAYS*RAYS];
            Arrays.fill(depth[0],Double.POSITIVE_INFINITY); Arrays.fill(depth[1],Double.NEGATIVE_INFINITY);
            double du=(g.high[u]-g.low[u])/RAYS,dv=(g.high[v]-g.low[v])/RAYS;
            // Fractional samples avoid vertices and shared diagonals. Rasterizing barycentric depths is independent
            // of the compiler's axis-separation and flood-fill algorithms.
            double firstU=g.low[u]+du*.3967,firstV=g.low[v]+dv*.5791;
            for(var t:faces) {
                double[] a=p[t.a()],b=p[t.b()],c=p[t.c()];
                double ux=b[u]-a[u],uy=b[v]-a[v],vx=c[u]-a[u],vy=c[v]-a[v];
                double determinant=ux*vy-uy*vx;
                if(Math.abs(determinant)<1.e-15)continue;
                int i0=Math.max(0,(int)Math.ceil((Math.min(a[u],Math.min(b[u],c[u]))-firstU)/du));
                int i1=Math.min(RAYS-1,(int)Math.floor((Math.max(a[u],Math.max(b[u],c[u]))-firstU)/du));
                int j0=Math.max(0,(int)Math.ceil((Math.min(a[v],Math.min(b[v],c[v]))-firstV)/dv));
                int j1=Math.min(RAYS-1,(int)Math.floor((Math.max(a[v],Math.max(b[v],c[v]))-firstV)/dv));
                for(int i=i0;i<=i1;i++)for(int j=j0;j<=j1;j++) {
                    double x=firstU+i*du-a[u], y=firstV+j*dv-a[v];
                    double w1=(x*vy-y*vx)/determinant,w2=(ux*y-uy*x)/determinant;
                    if(w1<0||w2<0||w1+w2>1)continue;
                    double d=a[axis]+w1*(b[axis]-a[axis])+w2*(c[axis]-a[axis]);
                    int idx=i*RAYS+j;
                    depth[0][idx]=Math.min(depth[0][idx],d);depth[1][idx]=Math.max(depth[1][idx],d);
                }
            }
            int[] point=new int[3];
            for(int i=0;i<RAYS;i++)for(int j=0;j<RAYS;j++) {
                double x=firstU+i*du, y=firstV+j*dv;
                double low=Double.POSITIVE_INFINITY, high=Double.NEGATIVE_INFINITY;
                for(Grid piece:pieces) {
                    if(x<piece.low[u] || x>=piece.high[u] || y<piece.low[v] || y>=piece.high[v])continue;
                    point[u]=(int)((x-piece.low[u])*piece.n[u]/(piece.high[u]-piece.low[u]));
                    point[v]=(int)((y-piece.low[v])*piece.n[v]/(piece.high[v]-piece.low[v]));
                    double width=(piece.high[axis]-piece.low[axis])/piece.n[axis];
                    for(point[axis]=0;point[axis]<piece.n[axis];point[axis]++) {
                        if(piece.cells.get((point[0]*piece.n[1]+point[1])*piece.n[2]+point[2])) {
                            low=Math.min(low,piece.low[axis]+width*point[axis]);
                            high=Math.max(high,piece.low[axis]+width*(point[axis]+1));
                        }
                    }
                }
                int idx=i*RAYS+j;
                counts.rays+=2;
                if(!Double.isFinite(depth[0][idx])) {if(Double.isFinite(low))counts.extra+=2;continue;}
                counts.hits+=2;
                if(!Double.isFinite(low)) {counts.missed+=2;continue;}
                for(int side=0;side<2;side++) {
                    double d=side==0?low:high;
                    int millimetres=(int)Math.ceil(1000*Math.abs(d-depth[side][idx])-1.e-7);
                    counts.error[Math.max(0,Math.min(millimetres,counts.error.length-1))]++;
                }
            }
        }
        return counts;
    }
}
