package com.oliver.daedalon.client.model.obj;

import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Projects opaque surfaces after placement; only atlas-crossing faces allocate clipped polygons. */
final class LanternSurfaceEmitter {
    private final List<Boolean> repeatMaterials;
    private final int glassTag, flameTag;
    private final RenderContext.QuadTransform materialPass;

    LanternSurfaceEmitter(List<Boolean> repeatMaterials, int glassTag, int flameTag,
                          RenderContext.QuadTransform materialPass) {
        this.repeatMaterials = List.copyOf(repeatMaterials);
        this.glassTag = glassTag;
        this.flameTag = flameTag;
        this.materialPass = materialPass;
    }

    void emit(Mesh mesh, LanternMeshTransform pose, Vec3d offset, BlockPos origin, RenderContext context) {
        emit(mesh,pose,offset,origin,context,-1);
    }

    void emit(Mesh mesh, LanternMeshTransform pose, Vec3d offset, BlockPos origin, RenderContext context, int outputTag) {
        QuadEmitter target = context.getEmitter();
        double[] s = new double[4], t = new double[4];
        double cx = pose.x(.5F, .5F) + offset.x, cy = pose.y(.5F) + offset.y, cz = pose.z(.5F, .5F) + offset.z;
        mesh.forEach(source -> {
            target.copyFrom(source);
            pose.transform(target);
            for (int v=0; v<4; v++) target.pos(v, target.x(v)+(float)offset.x,
                    target.y(v)+(float)offset.y, target.z(v)+(float)offset.z);
            int tag = ShaderTerrainNormalBridge.decodeObjMaterialTag(target.tag());
            if (tag == glassTag || tag == flameTag) {
                // Retain the baked pane, rim and flame UVs at both sizes.
                materialPass.transform(target);
                target.emit();
                return;
            }
            boolean repeat = tag >= 0 && tag < repeatMaterials.size() && repeatMaterials.get(tag);
            Direction projection = pose.rotateFace(ShaderTerrainNormalBridge.lanternProjection(source.tag()));
            double centreS = LanternWorldUv.s(projection, origin, cx, cz);
            double centreT = LanternWorldUv.t(projection, origin, cy, cz);
            double minS=Double.POSITIVE_INFINITY, maxS=Double.NEGATIVE_INFINITY;
            double minT=Double.POSITIVE_INFINITY, maxT=Double.NEGATIVE_INFINITY;
            for (int v=0; v<4; v++) {
                s[v] = centreS + pose.surfaceS(projection, source.u(v), source.v(v));
                t[v] = centreT + pose.surfaceT(projection, source.u(v), source.v(v));
                minS=Math.min(minS,s[v]); maxS=Math.max(maxS,s[v]);
                minT=Math.min(minT,t[v]); maxT=Math.max(maxT,t[v]);
            }
            double uOrigin=LanternWorldUv.origin(minS,repeat), vOrigin=LanternWorldUv.origin(minT,repeat);
            double period=repeat?6:1;
            if (maxT <= vOrigin+period && (repeat || maxS <= uOrigin+period)) {
                for (int v=0; v<4; v++) target.uv(v,(float)((s[v]-uOrigin)/(repeat?12:1)),
                        (float)((t[v]-vOrigin)/period));
                finish(target,repeat,outputTag);
                return;
            }
            // Do not wrap vertices independently: interpolate geometry at the tile seam instead.
            int count=samePosition(target,2,3)?3:4;
            List<LanternWorldUv.Vertex> vertices=new ArrayList<>(count);
            Direction nominal=target.nominalFace();
            for (int v=0; v<count; v++) vertices.add(new LanternWorldUv.Vertex(
                    target.x(v),target.y(v),target.z(v),target.normalX(v),target.normalY(v),target.normalZ(v),s[v],t[v]));
            for (var patch:LanternWorldUv.split(vertices,repeat)) {
                var polygon=patch.vertices();
                for (int i=1; i<polygon.size()-1; i++) {
                    target.copyFrom(source).nominalFace(nominal).cullFace(null);
                    for (int v=0; v<4; v++) {
                        var point=polygon.get(v==0?0:v==1?i:i+1);
                        target.pos(v,point.x(),point.y(),point.z());
                        target.normal(v,point.nx(),point.ny(),point.nz());
                        target.uv(v,patch.u(point),patch.v(point));
                    }
                    finish(target,repeat,outputTag);
                }
            }
        });
    }

    private void finish(QuadEmitter target, boolean repeat, int outputTag) {
        if (repeat) FriezeAtlasRepeatGuard.protect(target);
        materialPass.transform(target);
        // Only stone and aged stone use repeat sheets. Keep the exterior flag
        // on every clipped fragment until the placed lighting transform runs.
        if (outputTag >= 0) target.tag(ShaderTerrainNormalBridge.encodeObjTag(outputTag));
        else if (!repeat) target.tag(ShaderTerrainNormalBridge.encodeObjTag(
                ShaderTerrainNormalBridge.decodeObjMaterialTag(target.tag())));
        target.emit();
    }

    private static boolean samePosition(QuadView quad,int a,int b) {
        return quad.x(a)==quad.x(b) && quad.y(a)==quad.y(b) && quad.z(a)==quad.z(b);
    }

}
