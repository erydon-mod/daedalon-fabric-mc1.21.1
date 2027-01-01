package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.FountainAssemblyLayout;
import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.FinialBlock;
import com.oliver.daedalon.block.FinialSupport;
import com.oliver.daedalon.block.FriezeBlock;
import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.block.MonopterosBlock;
import com.oliver.daedalon.block.PlinthBlock;
import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import com.oliver.daedalon.glaux.GlauxRegistry;
import com.oliver.daedalon.registry.ModBlocks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.mesh.MeshBuilder;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.fluid.Fluids;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;

import java.lang.reflect.Proxy;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.Consumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Replays loaded terrain models after resource bake without opening a world. */
public final class ObjTerrainLightingClientProbe implements ClientModInitializer {
    private static final BlockPos ORIGIN = new BlockPos(-33, 79, -32);
    private static final Set<String> SIZES = Set.of("size", "width", "diameter");
    private static final Set<String> POSES = Set.of("facing", "offset", "orientation", "ionic_orientation", "ceiling",
            "mount", "canopy", "raised_base", "capital_support", "join", "half", "contents", "waterlogged", "lit");
    private static final Set<String> EXTRA_FINISHES = Set.of("bronze_monopteros_dome", "bronze_anthophoros_planter",
            "bronze_georgian_lantern", "bronze_obeliskos_monument", "striatus_aged_georgian_fountain_basin");

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getOverlay() != null || client.currentScreen == null) return;
            try {
                run(client);
                System.exit(0);
            } catch (Throwable failure) {
                failure.printStackTrace();
                System.exit(1);
            }
        });
    }

    private static void run(MinecraftClient client) {
        boolean sodiumSnapshot = ObjTerrainLightingClientProbeSnapshot.verify();
        List<Block> representatives = new ArrayList<>();
        for (Block block : ModBlocks.blocks()) {
            String id = Registries.BLOCK.getId(block).getPath();
            if ((id.startsWith("aganite_") && !id.startsWith("aganite_aged_")) || EXTRA_FINISHES.contains(id)) {
                representatives.add(block);
            }
        }
        representatives.add(ModBlocks.lanternChain());
        representatives.add(GlauxRegistry.BLOCK);

        BlockState plinth = representatives.stream().map(Block::getDefaultState)
                .filter(state -> state.getBlock() instanceof PlinthBlock block && block.supportsFountains())
                .findFirst().orElseThrow().with(PlinthBlock.SIZE, PlinthBlock.Size.LARGE);
        checkContacts(plinth);
        NbtCompound assembly = new NbtCompound();
        assembly.put("Plinth", NbtHelper.fromBlockState(plinth));
        assembly.putInt("BowlCount", FountainAssemblyLayout.maximumBowlCount());

        int cases = 0, tallStacks = 0, emissiveFaces = 0;
        long vertices = 0;
        double highest = 0, furthest = 0;
        // Replay each finish at its default and cover the full pose matrix on shared geometry.
        Set<Block> catalogue = new LinkedHashSet<>(ModBlocks.blocks());
        catalogue.addAll(representatives);
        for (Block block : catalogue) for (BlockState state : representatives.contains(block)
                ? variants(block.getDefaultState()) : Set.of(block.getDefaultState())) {
            var model = client.getBlockRenderManager().getModel(state);
            require(!model.isVanillaAdapter(), "Missing terrain model: " + state);
            FountainBasinBlockEntity basin = null;
            if (block instanceof FountainBasinBlock) {
                basin = new FountainBasinBlockEntity(ORIGIN, state);
                basin.readNbt(assembly, net.minecraft.registry.DynamicRegistryManager.EMPTY);
            }
            var capture = new Capture(state);
            ((FabricBakedModel) model).emitBlockQuads(view(state, basin), state, ORIGIN, () -> Random.create(0), capture.context);
            capture.flush();
            require(capture.transforms.isEmpty(), "Unbalanced terrain transforms: " + state);
            require(capture.vertices > 0, "No locally lit terrain vertices: " + state);
            if (block instanceof MonopterosBlock) {
                require(capture.domeInside > 0 && capture.domeOutside > 0, "Missing one face of the hollow dome: " + state);
            }
            if (basin != null) {
                require(capture.highest >= basin.layout(state).plinth().connectionY(), "Missing fountain bowls: " + state);
                if (capture.highest > 2.5) tallStacks++;
            }
            cases++;
            vertices += capture.vertices;
            highest = Math.max(highest, capture.highest);
            furthest = Math.max(furthest, capture.furthest);
            emissiveFaces += capture.emissiveFaces;
        }
        require(representatives.size() >= 90 && cases >= 300, "Registry sweep is missing expected families or sizes");
        require(highest >= 4.99 && furthest >= 3.99 && tallStacks > 0 && emissiveFaces > 0,
                "Missing large model, stacked-basin or emissive-lantern geometry");
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium")) {
            var basin = Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_georgian_fountain_basin")).getDefaultState();
            var model = ObjMeshBakedModel.unwrapAttachedModel(client.getBlockRenderManager().getModel(basin));
            require(model instanceof ObjMeshBakedModel, "Missing Georgian fountain terrain model");
            verifyRaisedBaseLight((FabricBakedModel) model, basin);
        }
        System.out.printf("DAEDALON_OBJ_LIGHTING_CHECKS_OK models=%d states=%d litVertices=%d emissiveFaces=%d "
                        + "tallFountainStates=%d highest=%.3f furthest=%.3f sodiumSnapshot=%s%n",
                catalogue.size(), cases, vertices, emissiveFaces, tallStacks, highest, furthest, sodiumSnapshot);
    }

    private static void checkContacts(BlockState plinth) {
        for (var support : List.of(Blocks.STONE, Blocks.AIR, Blocks.GLASS, Blocks.WATER, Blocks.STONE_SLAB)) {
            var world = (BlockRenderView) Proxy.newProxyInstance(BlockRenderView.class.getClassLoader(),
                    new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> {
                        BlockPos p = (BlockPos) args[args.length - 1];
                        boolean contact = p.getY() < ORIGIN.getY() || p.getX() < ORIGIN.getX();
                        return switch (method.getName()) {
                            case "getBlockState" -> ORIGIN.equals(p) ? plinth
                                    : (contact ? support : Blocks.AIR).getDefaultState();
                            case "getLightLevel" -> contact ? 0 : args[0] == LightType.BLOCK ? 12 : 8;
                            default -> throw new AssertionError("Unexpected contact query " + method);
                        };
                    });
            try (var light = DecorSurfaceLighting.acquire(world, ORIGIN)) {
                boolean solid = support == Blocks.STONE;
                require(light.lightAt(.5f, 0, .5f) == ((64 << 16) | (solid ? 192 : 96)), "floor " + support);
                require(light.lightAt(0, .5f, .5f) == ((64 << 16) | (solid ? 192 : 96)), "wall " + support);
                require(light.lightAt(0, 0, .5f) == ((32 << 16) | (solid ? 192 : 48)), "corner " + support);
                require(light.lightAt(.5f, -.5f, .5f) == 0, "inside support " + support);
            }
        }
    }

    private static Set<BlockState> variants(BlockState initial) {
        if (initial.contains(FriezeBlock.MANUAL_CORNER)) initial = initial.with(FriezeBlock.MANUAL_CORNER, FriezeBlock.CornerMode.CORNER);
        Set<BlockState> sized = new LinkedHashSet<>();
        sized.add(initial);
        for (Property<?> property : initial.getProperties()) {
            if (SIZES.contains(property.getName())) addValues(sized, initial, property);
        }
        Set<BlockState> states = new LinkedHashSet<>(sized);
        for (BlockState size : sized) {
            for (Property<?> property : size.getProperties()) {
                if (POSES.contains(property.getName())) addValues(states, size, property);
            }
            if (size.getBlock() instanceof LanternBlock) {
                states.add(size.with(LanternBlock.MOUNT, LanternBlock.Mount.HANGING)
                        .with(LanternBlock.CANOPY, true).with(LanternBlock.LIT, true));
            } else if (size.getBlock() instanceof FinialBlock) {
                states.add(size.with(FinialBlock.SUPPORT, FinialSupport.Profile.COPING_GRAND_STEEP_UPPER_OFFSET));
            } else if (size.getBlock() instanceof FountainBasinBlock) {
                states.add(size.with(FountainBasinBlock.RAISED_BASE, true).with(FountainBasinBlock.WATERLOGGED, true));
            }
        }
        return states;
    }

    private static <T extends Comparable<T>> void addValues(Set<BlockState> states, BlockState state, Property<T> property) {
        for (T value : property.getValues()) states.add(state.with(property, value));
    }

    private static BlockRenderView view(BlockState state, FountainBasinBlockEntity basin) {
        return (BlockRenderView) Proxy.newProxyInstance(BlockRenderView.class.getClassLoader(),
                new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getBlockState" -> ORIGIN.equals(args[0]) ? state : Blocks.AIR.getDefaultState();
                    case "getBlockEntity" -> ORIGIN.equals(args[0]) ? basin : null;
                    case "getFluidState" -> ORIGIN.equals(args[0]) ? state.getFluidState() : Fluids.EMPTY.getDefaultState();
                    case "getLightLevel" -> {
                        BlockPos pos = (BlockPos) args[1];
                        if (state.getBlock() instanceof MonopterosBlock) {
                            // A lit cavity under an exposed roof gives opposite contrasts in the two channels.
                            boolean inside = MonopterosSurfaceLighting.insideSample(state.get(MonopterosBlock.DIAMETER),
                                    pos.getX() - ORIGIN.getX(), pos.getY() - ORIGIN.getY(), pos.getZ() - ORIGIN.getZ());
                            if (args[0] == LightType.SKY) yield inside ? 0 : 15;
                            yield inside ? 12 : 3;
                        }
                        yield args[0] == LightType.BLOCK
                                ? 7 + pos.getX() - ORIGIN.getX() + pos.getZ() - ORIGIN.getZ()
                                : 4 + pos.getY() - ORIGIN.getY();
                    }
                    case "getBottomY" -> -64;
                    case "getHeight" -> 384;
                    case "getColor" -> 0x3f76e4;
                    default -> throw new AssertionError("Unexpected terrain view operation: " + method.getName());
                });
    }

    static void verifyRaisedBaseLight(FabricBakedModel model, BlockState basin) {
        BlockState raised = basin.with(FountainBasinBlock.RAISED_BASE, true)
                .with(FountainBasinBlock.WATERLOGGED, false);
        fixture(model, raised, Blocks.STONE.getDefaultState(),     0, 15,  96, 240);
        fixture(model, raised, Blocks.STONE.getDefaultState(),     0, 15, 240, 240);
        fixture(model, raised.with(FountainBasinBlock.WATERLOGGED, true),
                Blocks.STONE.getDefaultState(),                     0, 15,  96, 240);
        fixture(model, raised, Blocks.AIR.getDefaultState(),       0, 15,  96, 120);
        fixture(model, raised, Blocks.STONE_SLAB.getDefaultState(),0, 15,  96, 120);
        fixture(model, raised, Blocks.STONE.getDefaultState(),     0,  4,  16,  32);
        fixture(model, raised, Blocks.STONE.getDefaultState(),     0,  0,   0,   0);
        fixture(model, raised, Blocks.WATER.getDefaultState(),     6,  8,  32, 112);
    }

    private static void fixture(FabricBakedModel model, BlockState state, BlockState below,
                                int lowerSky, int upperSky, int nativeSky, int expectedFoot) {
        var world = (BlockRenderView) Proxy.newProxyInstance(BlockRenderView.class.getClassLoader(),
                new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getBlockState" -> {
                        BlockPos p = (BlockPos) args[0];
                        yield ORIGIN.equals(p) ? state
                                : p.getY() < ORIGIN.getY() ? below : Blocks.AIR.getDefaultState();
                    }
                    case "getBlockEntity" -> null;
                    case "getFluidState" -> {
                        BlockPos p = (BlockPos) args[0];
                        yield ORIGIN.equals(p) ? state.getFluidState()
                                : p.getY() < ORIGIN.getY() ? below.getFluidState() : Fluids.EMPTY.getDefaultState();
                    }
                    case "getLightLevel" -> args[0] == LightType.BLOCK ? 4
                            : ((BlockPos) args[1]).getY() < ORIGIN.getY() ? lowerSky : upperSky;
                    case "getBottomY" -> -64;
                    case "getHeight" -> 384;
                    case "getColor" -> 0x3f76e4;
                    default -> throw new AssertionError("Unexpected D5 view operation: " + method);
                });

        var capture = new Capture(state);
        int[] seen = new int[3]; // foot, underside, upper geometry
        int nativePacked = (nativeSky << 16) | 96;
        capture.lightCheck = q -> {
            if (q.material().emissive()) return;
            var face = q.nominalFace();
            for (int v = 0; v < 4; v++) {
                float y = q.y(v);
                boolean foot = y == 0 && face != null && face.getAxis().isHorizontal();
                if (foot) seen[0]++;
                if (y == 0 && face == net.minecraft.util.math.Direction.DOWN) seen[1]++;
                if (y > 1.05F) seen[2]++;
                if (y < 0) continue;
                int baselineSky = Math.round(16 * (lowerSky
                        + (upperSky - lowerSky) * Math.min(1, .5F + y)));
                int expectedSky = foot ? expectedFoot : Math.max(nativeSky, baselineSky);
                require((q.lightmap(v) & 0xffff) == 64, "D5 changed sampled block light");
                // The exact installed merge called by both non-emissive shadeQuad branches.
                // Its return value is the packed integer passed to Vertex.light.
                DecorSurfaceLighting.saveBlockChannel(q);
                q.lightmap(v, sodiumBrightness(q.lightmap(v), nativePacked));
                DecorSurfaceLighting.restoreBlockChannel(q);
                int encoded = q.lightmap(v);
                int expected = (expectedSky << 16) | (ShaderTerrainNormalBridge.isContainedWaterQuad(q.tag()) ? 96 : 64);
                require(encoded == expected, String.format(
                        "D5 %s y=%.4f floor=%s nativeSky=%d expected=0x%08X actual=0x%08X",
                        face, y, below, nativeSky, expected, encoded));
            }
        };
        model.emitBlockQuads(world, state, ORIGIN, () -> Random.create(0), capture.context);
        capture.flush();
        require(capture.transforms.isEmpty(), "Unbalanced D5 transforms");
        require(seen[0] > 0 && seen[1] > 0 && seen[2] > 0, "D5 fixture missed required geometry");
        System.out.printf("DAEDALON_RAISED_BASE_LIGHT_OK floor=%s sky=%d/%d nativeSky=%d footSky=%d vertices=%d/%d/%d%n",
                below, lowerSky, upperSky, nativeSky, expectedFoot, seen[0], seen[1], seen[2]);
    }

    // Retain the optional renderer's exact merge without making it a compilation requirement.
    private static final class SodiumMerge {
        private static final MethodHandle BRIGHTNESS = find();

        private static MethodHandle find() {
            try {
                return MethodHandles.publicLookup().findStatic(Class.forName("net.caffeinemc.mods.sodium.client.render.frapi.helper.ColorHelper"),
                        "maxBrightness", MethodType.methodType(int.class, int.class, int.class));
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError("Sodium lightmap merge unavailable", exception);
            }
        }
    }

    private static int sodiumBrightness(int sampled, int nativeLight) {
        try {
            return (int) SodiumMerge.BRIGHTNESS.invokeExact(sampled, nativeLight);
        } catch (Throwable failure) {
            throw new AssertionError("Could not evaluate Sodium lightmap merge", failure);
        }
    }

    private static void require(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }

    private static final class Capture {
        private Consumer<MutableQuadView> lightCheck;
        private final BlockState state;
        private final DecorSurfaceLighting unfilteredDomeLight;
        private final Renderer renderer = Objects.requireNonNull(RendererAccess.INSTANCE.getRenderer());
        private final ArrayDeque<RenderContext.QuadTransform> transforms = new ArrayDeque<>();
        private final QuadEmitter quad = renderer.meshBuilder().getEmitter();
        private MeshBuilder pending = renderer.meshBuilder();
        private long vertices;
        private int emissiveFaces;
        private int domeInside, domeOutside;
        private double highest, furthest;
        private final RenderContext context = (RenderContext) Proxy.newProxyInstance(RenderContext.class.getClassLoader(),
                new Class<?>[]{RenderContext.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getEmitter" -> pending.getEmitter();
                    case "pushTransform" -> { flush(); transforms.push((RenderContext.QuadTransform) args[0]); yield null; }
                    case "popTransform" -> { flush(); transforms.pop(); yield null; }
                    default -> throw new AssertionError("Unexpected terrain emission operation: " + method.getName());
                });

        Capture(BlockState state) {
            this.state = state;
            unfilteredDomeLight = state.getBlock() instanceof MonopterosBlock
                    ? new DecorSurfaceLighting(view(state, null)::getLightLevel, ORIGIN) : null;
        }

        private void flush() {
            var mesh = pending.build();
            pending = renderer.meshBuilder();
            mesh.forEach(source -> {
                quad.copyFrom(source);
                for (var transform : transforms) if (!transform.transform(quad)) return;
                if (lightCheck != null) {
                    lightCheck.accept(quad);
                    return;
                }
                if (quad.material().emissive()) {
                    emissiveFaces++;
                    return;
                }
                boolean emittingLamp = state.getBlock() instanceof LanternBlock && LanternBlock.lightLevel(state) > 0;
                if (!emittingLamp && !ShaderTerrainNormalBridge.isContainedWaterQuad(quad.tag())
                        && !ShaderTerrainNormalBridge.isGlazingObjQuad(quad.tag())
                        && !ShaderTerrainNormalBridge.isFlameObjQuad(quad.tag())) {
                    if (!ShaderTerrainNormalBridge.preservesBlockLight(quad.tag())) {
                        throw new AssertionError("Missing local block light: " + state + ", tag " + quad.tag());
                    }
                    // A maximally lit owner must never flatten a directional gradient on the mesh.
                    DecorSurfaceLighting.saveBlockChannel(quad);
                    for (int i = 0; i < 4; i++) quad.lightmap(i, DecorSurfaceLighting.brighter(quad.lightmap(i), 240));
                    DecorSurfaceLighting.restoreBlockChannel(quad);
                }
                var side = MonopterosSurfaceLighting.Side.ALL;
                if (unfilteredDomeLight != null) {
                    require(ShaderTerrainNormalBridge.preservesBlockLight(quad.tag()), "Missing dome-light marker");
                    side = MonopterosSurfaceLighting.surface(state.get(MonopterosBlock.DIAMETER), quad);
                    if (side == MonopterosSurfaceLighting.Side.INSIDE) domeInside++;
                    else domeOutside++;
                }
                for (int vertex = 0; vertex < 4; vertex++) {
                    float x = quad.x(vertex), y = quad.y(vertex), z = quad.z(vertex);
                    if (state.getBlock() instanceof PlinthBlock) {
                        var face = quad.faceNormal();
                        float dot = face.x * quad.normalX(vertex) + face.y * quad.normalY(vertex) + face.z * quad.normalZ(vertex);
                        // Leave room for the renderer's packed components and tiny relief triangles.
                        if (!quad.hasNormal(vertex) || !(dot > .06f)) {
                            throw new AssertionError("Invalid plinth normal on " + state + " at " + x + "," + y + "," + z + ": " + dot);
                        }
                    }
                    boolean directional = unfilteredDomeLight == null && quad.hasNormal(vertex)
                            && ShaderTerrainNormalBridge.preservesBlockLight(quad.tag());
                    float incident = directional ? .5f * (quad.normalX(vertex) + quad.normalZ(vertex)) : 0;
                    int block = switch (side) {
                        case ALL -> Math.round((6 + x + z + incident) * 16);
                        case INSIDE -> 12 * 16;
                        case OUTSIDE -> 3 * 16;
                    };
                    int sky = switch (side) {
                        case ALL -> Math.round((3.5F + y) * 16);
                        case INSIDE -> unfilteredDomeLight.lightAt(x, y, z) >>> 16;
                        case OUTSIDE -> 15 * 16;
                    };
                    int actual = quad.lightmap(vertex);
                    if (Math.abs((actual & 0xffff) - block) > 1 || Math.abs((actual >>> 16) - sky) > 1) {
                        throw new AssertionError("Wrong local lighting for " + state + " at " + x + "," + y + "," + z
                                + " expected " + block + "/" + sky + " got " + (actual & 0xffff) + "/" + (actual >>> 16));
                    }
                    vertices++;
                    highest = Math.max(highest, y);
                    furthest = Math.max(furthest, Math.max(Math.abs(x - .5), Math.abs(z - .5)));
                }
            });
        }
    }
}
