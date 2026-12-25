package com.oliver.daedalon.client.model.obj;

import com.google.gson.JsonParser;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourcePack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static com.oliver.daedalon.client.model.obj.MeshTestResources.method;
import static org.junit.jupiter.api.Assertions.*;

/** Replays the real Astragalos diagonal-bevel failure through the production loader/projector. */
final class AstragalosProjectionTest {
    private static final Identifier DEFINITION=new Identifier("daedalon","models/mesh/plinth_astragalos.json");

    @Test void actualAdjacentBevelTrianglesKeepOneBasisAndContinuousSharedEdgeUvs() throws Exception {
        ResourceManager resources=resources(false);
        ObjMeshDefinition definition=ObjMeshDefinition.load(resources,DEFINITION);
        assertEquals(ObjMeshDefinition.UvProjection.AXIS_STABILIZED_BOX,definition.uvProjection());
        assertEquals(ObjMeshDefinition.UvProjection.BOX,definition.materialUvProjections().get("none"));
        ObjMeshData data=ObjMeshParser.parse(resources,definition);
        List<ObjMeshData.Vec3> positions=MeshTestResources.transformed(definition,data);
        // Zero-based source faces34/35 (OBJ triangles35/36) are the two halves
        // of one bevel quad. Their centroids fall on opposite radial axes.
        var a=data.faces().get(34);var b=data.faces().get(35);
        Method normal=method(ObjMeshBakedModel.class,"geometricNormal",List.class,List.class);
        var na=(ObjMeshData.Vec3)normal.invoke(null,positions,a.vertices());
        var nb=(ObjMeshData.Vec3)normal.invoke(null,positions,b.vertices());
        assertEquals(na.x(),nb.x(),1e-6);assertEquals(na.y(),nb.y(),1e-6);assertEquals(na.z(),nb.z(),1e-6);
        Method closest=method(ObjMeshBakedModel.class,"closestAxis",ObjMeshData.Vec3.class);
        Direction nominal=(Direction)closest.invoke(null,na);
        Object current=MeshTestResources.projector(definition, positions, WorldTexturePhase.detailedSurface());
        Object ca=choice(current,positions,a,na,nominal),cb=choice(current,positions,b,nb,nominal);
        assertEquals(face(ca),face(cb),"Coplanar triangles must share one projection basis");
        assertEquals(nominal,face(ca));
        List<Integer> shared=a.vertices().stream().map(ObjMeshData.VertexRef::positionIndex)
                .filter(index->b.vertices().stream().anyMatch(ref->ref.positionIndex()==index)).toList();
        assertEquals(2,shared.size(),"Regression pair must still share an actual geometry edge");
        for(int index:shared) assertArrayEquals(uv(current,ca,positions.get(index)),uv(current,cb,positions.get(index)),1e-7F,
                "Shared bevel edge acquired a diagonal texture discontinuity");

        // Removing only the authored material override recreates the original
        // production failure, proving this is not a generic box-mapping test.
        ObjMeshDefinition old=ObjMeshDefinition.load(resources(true),DEFINITION);
        Object previous=MeshTestResources.projector(old, positions, WorldTexturePhase.detailedSurface());
        Object oldA=choice(previous,positions,a,na,nominal),oldB=choice(previous,positions,b,nb,nominal);
        assertNotEquals(face(oldA),face(oldB),"The actual source pair must reproduce the old centroid-dependent basis change");
        float[] previousA=uv(previous,oldA,positions.get(shared.get(0))),previousB=uv(previous,oldB,positions.get(shared.get(0)));
        assertTrue(Math.abs(previousA[0]-previousB[0])>.01,"Counterfactual source mapping must retain the visible UV mismatch");
    }

    @ParameterizedTest
    @CsvSource({"bathron, 827, 828, false", "bathron, 571, 572, true",
            "stephanos, 35, 36, false", "stephanos, 35, 36, true",
            "stephanos, 867, 868, false", "stephanos, 867, 868, true",
            "triphyllon, 21, 22, false", "triphyllon, 21, 22, true"})
    void plinthBevelDiagonalsKeepOnePhysicalTextureField(String style, int first, int second,
                                                          boolean packaged) throws Exception {
        var resources = packaged ? MeshTestResources.packaged() : MeshTestResources.reference();
        var id = new Identifier("daedalon", "models/mesh/plinth_" + style + ".json");
        var definition = ObjMeshDefinition.load(resources, id);
        var mesh = ObjMeshParser.parse(resources, definition);
        var positions = MeshTestResources.transformed(definition, mesh);
        var projector = MeshTestResources.projector(definition, positions, WorldTexturePhase.detailedSurface());
        var a = mesh.faces().get(first - 1);
        var b = mesh.faces().get(second - 1);
        var geometric = method(ObjMeshBakedModel.class, "geometricNormal", List.class, List.class);
        var axis = method(ObjMeshBakedModel.class, "closestAxis", ObjMeshData.Vec3.class);
        var na = (ObjMeshData.Vec3) geometric.invoke(null, positions, a.vertices());
        var nb = (ObjMeshData.Vec3) geometric.invoke(null, positions, b.vertices());
        assertTrue(na.x()*nb.x() + na.y()*nb.y() + na.z()*nb.z() > .99999);
        var ca = choice(projector, positions, a, na, (Direction) axis.invoke(null, na));
        var cb = choice(projector, positions, b, nb, (Direction) axis.invoke(null, nb));
        assertEquals(face(ca), face(cb), "The texture basis must span the diagonal of the flat cut");
        var shared = a.vertices().stream().map(ObjMeshData.VertexRef::positionIndex)
                .filter(index -> b.vertices().stream().anyMatch(ref -> ref.positionIndex() == index)).toList();
        assertEquals(2, shared.size());
        for (int index : shared) {
            var vertex = positions.get(index);
            assertArrayEquals(uv(projector, ca, vertex), uv(projector, cb, vertex), 1e-7F);
        }
        var p = positions.get(shared.get(0));
        var q = positions.get(shared.get(1));
        var aUv = uv(projector, ca, p);
        var bUv = uv(projector, ca, q);
        var direction = face(ca).getAxis();
        float du = direction == Direction.Axis.X ? q.z() - p.z() : q.x() - p.x();
        float dv = direction == Direction.Axis.Y ? q.z() - p.z() : q.y() - p.y();
        assertEquals(Math.abs(du), Math.abs(bUv[0] - aUv[0]) * 6, 1e-6F);
        assertEquals(Math.abs(dv), Math.abs(bUv[1] - aUv[1]) * 6, 1e-6F);
    }

    private static Object choice(Object projector,List<ObjMeshData.Vec3> positions,ObjMeshData.Face face,ObjMeshData.Vec3 normal,Direction nominal) throws Exception {
        return method(projector.getClass(),"chooseProjection",List.class,List.class,String.class,ObjMeshData.Vec3.class,Direction.class)
                .invoke(projector,positions,face.vertices(),face.material(),normal,nominal);
    }
    private static Direction face(Object choice) throws Exception { return (Direction)method(choice.getClass(),"face").invoke(choice); }
    private static float[] uv(Object projector,Object choice,ObjMeshData.Vec3 position) throws Exception {
        float[] u={0},v={0};
        method(projector.getClass(),"project",float[].class,float[].class,int.class,ObjMeshData.Vec3.class,choice.getClass())
                .invoke(projector,u,v,0,position,choice);
        return new float[]{u[0],v[0]};
    }
    static ResourceManager resources(boolean omitMaterialOverride) {
        ResourcePack pack=(ResourcePack)Proxy.newProxyInstance(ResourcePack.class.getClassLoader(),new Class<?>[]{ResourcePack.class},
                (proxy,method,args)->method.getName().equals("getName")?"actual Astragalos source assets":null);
        return (ResourceManager)Proxy.newProxyInstance(ResourceManager.class.getClassLoader(),new Class<?>[]{ResourceManager.class},(proxy,method,args)->{
            if(!method.getName().equals("getResource")) throw new AssertionError("Unexpected resource operation: "+method.getName());
            Identifier id=(Identifier)args[0];
            Path path=Path.of("src/main/resources/assets",id.getNamespace(),id.getPath());
            if(!Files.isRegularFile(path)) return Optional.empty();
            return Optional.of(new Resource(pack,()->{
                if(omitMaterialOverride && id.equals(DEFINITION)) {
                    var json=JsonParser.parseString(Files.readString(path)).getAsJsonObject();json.remove("material_uv_projections");
                    return new ByteArrayInputStream(json.toString().getBytes(StandardCharsets.UTF_8));
                }
                return Files.newInputStream(path);
            }));
        });
    }
}
