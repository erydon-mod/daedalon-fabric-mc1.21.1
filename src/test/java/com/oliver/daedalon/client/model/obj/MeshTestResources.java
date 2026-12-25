package com.oliver.daedalon.client.model.obj;

import net.minecraft.resource.DirectoryResourcePack;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Real OBJ parser inputs, either the authoring tree or Gradle's processed runtime resources. */
final class MeshTestResources {
    private MeshTestResources() {}

    static ResourceManager reference() {
        return resources(false);
    }

    static ResourceManager packaged() {
        return resources(true);
    }

    static Method method(Class<?> owner, String name, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = owner.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    static List<ObjMeshData.Vec3> transformed(ObjMeshDefinition definition, ObjMeshData data) throws ReflectiveOperationException {
        Class<?> type = Class.forName(ObjMeshBakedModel.class.getName() + "$Transform");
        Object transform = method(type, "create", ObjMeshDefinition.class, ObjMeshData.Bounds.class)
                .invoke(null, definition, data.originalBounds());
        Method transformPoint = method(type, "position", ObjMeshData.Vec3.class);
        var positions = new ArrayList<ObjMeshData.Vec3>(data.positions().size());
        for (var p : data.positions()) positions.add((ObjMeshData.Vec3) transformPoint.invoke(transform, p));
        return positions;
    }

    static Object projector(ObjMeshDefinition definition, List<ObjMeshData.Vec3> positions,
                            WorldTexturePhase.Layout layout) throws ReflectiveOperationException {
        Class<?> type = Class.forName(ObjMeshBakedModel.class.getName() + "$UvProjector");
        return method(type, "create", ObjMeshDefinition.class, List.class, ObjMeshData.Bounds.class, WorldTexturePhase.Layout.class)
                .invoke(null, definition, positions, ObjMeshData.Bounds.of(positions), layout);
    }

    record MappedFace(ObjMeshData.Vec3 normal, Direction nominal, float[] u, float[] v, boolean projected) { }

    /** Exercise authored UV selection, repair and forced projection through the actual face baker. */
    static final class FaceMapper {
        private final ObjMeshDefinition definition;
        private final ObjMeshData mesh;
        private final List<ObjMeshData.Vec3> positions;
        private final Object projector, counters;
        private final Method normal, closest, faceUvs, u, v;
        private final Field repairedFaces;

        FaceMapper(ObjMeshDefinition definition, ObjMeshData mesh, List<ObjMeshData.Vec3> positions,
                   WorldTexturePhase.Layout layout) throws ReflectiveOperationException {
            this(definition, mesh, positions, layout, true);
        }

        FaceMapper(ObjMeshDefinition definition, ObjMeshData mesh, List<ObjMeshData.Vec3> positions,
                   WorldTexturePhase.Layout layout, boolean groupArchitecturalFaces) throws ReflectiveOperationException {
            this.definition = definition;
            this.mesh = mesh;
            this.positions = positions;
            this.projector = projector(definition, positions, layout);
            if (groupArchitecturalFaces) {
                method(projector.getClass(), "preparePatches", ObjMeshData.class, List.class)
                        .invoke(projector, mesh, positions);
            }
            var model = ObjMeshBakedModel.class;
            var counterType = Class.forName(model.getName() + "$BakeCounters");
            var constructor = counterType.getDeclaredConstructor(int.class);
            constructor.setAccessible(true);
            counters = constructor.newInstance(mesh.materialCount());
            repairedFaces = counterType.getDeclaredField("repairedUvFaceCount");
            repairedFaces.setAccessible(true);
            normal = method(model, "geometricNormal", List.class, List.class);
            closest = method(model, "closestAxis", ObjMeshData.Vec3.class);
            faceUvs = method(model, "faceUvs", ObjMeshDefinition.class, ObjMeshData.class, List.class,
                    projector.getClass(), ObjMeshData.Face.class, ObjMeshData.Vec3.class, Direction.class, counterType);
            u = method(faceUvs.getReturnType(), "u");
            v = method(faceUvs.getReturnType(), "v");
        }

        MappedFace read(ObjMeshData.Face face) throws ReflectiveOperationException {
            var n = (ObjMeshData.Vec3) normal.invoke(null, positions, face.vertices());
            if (n == null) return null;
            var direction = (Direction) closest.invoke(null, n);
            int previousRepairs = repairedFaces.getInt(counters);
            Object mapped = faceUvs.invoke(null, definition, mesh, positions, projector, face, n, direction, counters);
            return new MappedFace(n, direction, (float[]) u.invoke(mapped), (float[]) v.invoke(mapped),
                    repairedFaces.getInt(counters) > previousRepairs);
        }
    }

    private static ResourceManager resources(boolean packaged) {
        var pack = new DirectoryResourcePack(com.oliver.daedalon.client.TestResourcePacks.info("Daedalon mesh test"), Path.of("src/main/resources"));
        return (ResourceManager) Proxy.newProxyInstance(ResourceManager.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("getResource")) throw new AssertionError(method);
                    Identifier id = (Identifier) args[0];
                    InputSupplier<InputStream> input;
                    if (packaged) {
                        var url = MeshTestResources.class.getResource("/assets/" + id.getNamespace() + "/" + id.getPath());
                        input = url == null ? null : url::openStream;
                    } else {
                        input = pack.open(ResourceType.CLIENT_RESOURCES, id);
                    }
                    return input == null ? Optional.empty() : Optional.of(new Resource(pack, input));
                });
    }
}
