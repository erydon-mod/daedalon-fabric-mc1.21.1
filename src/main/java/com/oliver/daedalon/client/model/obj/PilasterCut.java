package com.oliver.daedalon.client.model.obj;

import net.minecraft.util.math.Direction;
import java.util.*;
import java.util.function.Consumer;
import static com.oliver.daedalon.client.model.obj.CapitalWorldMesh.*;

/** Bake-only half-space clip and oriented, nonzero-winding section fill. */
final class PilasterCut {
    final Direction out;
    final int axis,u,v;
    final boolean above;
    final double at;
    final Plane plane;
    final List<Edge> edges = new ArrayList<>();
    record Edge(double a,double b,double c,double d) {
        double x(double y) { return y==b?a:y==d?c:a+(c-a)*((y-b)/(d-b)); }
    }
    PilasterCut(Direction out,double at) {
        this.out=out; this.at=at;
        axis=out.getOffsetX()!=0?0:out.getOffsetY()!=0?1:2;
        u=(axis+1)%3; v=(axis+2)%3;
        above=out.getOffsetX()+out.getOffsetY()+out.getOffsetZ()<0;
        plane=new Plane(axis==0?1:0,axis==1?1:0,axis==2?1:0,at);
    }
    List<Vertex> keep(List<Vertex> input) {
        var p=clip(input,plane,above);
        if (polygonArea(p)==0 || p.stream().allMatch(q->q.axis(axis)==at)) return List.of();
        for(int i=0;i<p.size();i++) {
            var a=p.get(i); var b=p.get((i+1)%p.size());
            if(a.axis(axis)==at && b.axis(axis)==at && a.axis(v)!=b.axis(v))
                edges.add(new Edge(a.axis(u),a.axis(v),b.axis(u),b.axis(v)));
        }
        return p;
    }
    Vertex point(double s,double t) {
        double[] xyz=new double[3]; xyz[axis]=at; xyz[u]=s; xyz[v]=t;
        return new Vertex(xyz[0],xyz[1],xyz[2],out.getOffsetX(),out.getOffsetY(),out.getOffsetZ(),-1,0);
    }
    void seal(Consumer<List<Vertex>> emit) {
        var levels=new TreeSet<Double>();
        for(int i=0;i<edges.size();i++) {
            Edge e=edges.get(i); levels.add(e.b); levels.add(e.d);
            for(int j=0;j<i;j++) {
                Edge f=edges.get(j);
                double lo=Math.max(Math.min(e.b,e.d),Math.min(f.b,f.d));
                double hi=Math.min(Math.max(e.b,e.d),Math.max(f.b,f.d));
                if(lo>=hi) continue;
                double a=e.x(lo)-f.x(lo), b=e.x(hi)-f.x(hi);
                if(a*b<0) levels.add(lo+(hi-lo)*a/(a-b));
            }
        }
        double lo=Double.NaN;
        for(double hi:levels) {
            double mid=(lo+hi)*.5;
            if(mid>lo && mid<hi) {
                var active=edges.stream().filter(e->mid>Math.min(e.b,e.d) && mid<Math.max(e.b,e.d))
                        .sorted(Comparator.comparingDouble(e->e.x(mid))).toList();
                int winding=0; Edge left=null;
                for(Edge e:active) {
                    if(winding==0) left=e;
                    winding+=e.d>e.b?1:-1;
                    if(winding!=0 || left.x(mid)>=e.x(mid)) continue;
                    var a=point(left.x(lo),lo); var b=point(e.x(lo),lo);
                    var c=point(e.x(hi),hi); var d=point(left.x(hi),hi);
                    emit.accept(above?List.of(d,c,b,a):List.of(a,b,c,d));
                }
            }
            lo=hi;
        }
    }
}
