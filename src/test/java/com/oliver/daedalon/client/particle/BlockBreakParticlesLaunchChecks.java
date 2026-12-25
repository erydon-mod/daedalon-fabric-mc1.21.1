package com.oliver.daedalon.client.particle;

import com.oliver.daedalon.block.MonopterosBlock;
import com.oliver.daedalon.block.MonopterosPartBlock;
import com.oliver.daedalon.block.LandingParticleSurface;
import com.oliver.daedalon.client.model.obj.LandingParticleModelsLaunchChecks;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

import java.lang.reflect.Field;

/** Calls the transformed ParticleManager without creating a window, world or graphics context. */
public final class BlockBreakParticlesLaunchChecks {
    private BlockBreakParticlesLaunchChecks() { }

    /** Run after Minecraft bootstrap, while the test registry is still writable. */
    public static void run() throws Exception {
        LandingParticleModelsLaunchChecks.run();
        Field singleton = field(MinecraftClient.class, "instance");
        Object previous = singleton.get(null);
        try {
            MinecraftClient client = allocate(MinecraftClient.class);
            BlockRenderManager renderer = allocate(BlockRenderManager.class);
            field(BlockRenderManager.class, "models").set(renderer, new BlockModels(null) {
                @Override public Sprite getModelParticleSprite(BlockState state) { return null; }
            });
            field(MinecraftClient.class, "blockRenderManager").set(client, renderer);
            field(MinecraftClient.class, "blockColors").set(client, new BlockColors());
            singleton.set(null, client);
            // Pre-launch skips the shader reload that initializes Iris's per-block render layers.
            // Supply the ordinary no-shader map, leaving Iris's real particle mixin installed.
            if (FabricLoader.getInstance().isModLoaded("iris")) {
                Class<?> type = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
                Object settings = type.getField("INSTANCE").get(null);
                if (type.getMethod("getBlockTypeIds").invoke(settings) == null) {
                    type.getMethod("setBlockTypeIds", java.util.Map.class).invoke(settings, java.util.Map.of());
                }
            }
            Counter manager = allocate(Counter.class);
            checkMiningHitParticles(manager);
            require(count(manager, Blocks.STONE.getDefaultState()) == 64, "Vanilla stone debris changed");
            require(count(manager, fixture("unrelated", "cube", VoxelShapes.fullCube())) == 64,
                    "Other namespaces must retain vanilla debris");
            require(count(manager, fixture("daedalon", "cube", VoxelShapes.fullCube())) == 16,
                    "Own namespace must reach the actual ParticleManager cap");
            int otherExpected = FabricLoader.getInstance().isModLoaded("erydon") ? 16 : 64;
            require(count(manager, fixture("erydon", "cube", VoxelShapes.fullCube())) == otherExpected,
                    "The other mod's independent mixin must compose without double emission");
            require(count(manager, fixture("daedalon", "empty", VoxelShapes.empty())) == 0,
                    "Empty outlines must stay empty");
            require(count(manager, Blocks.AIR.getDefaultState()) == 0, "Air unexpectedly emitted debris");
            VoxelShape fragmented = VoxelShapes.empty();
            for (int i = 0; i < 32; i++) {
                double x = (i % 4) / 4.0, y = (i / 4 % 4) / 4.0, z = (i / 16) / 2.0;
                fragmented = VoxelShapes.union(fragmented,
                        VoxelShapes.cuboid(x, y, z, x + 0.1, y + 0.1, z + 0.1));
            }
            require(fragmented.getBoundingBoxes().size() > 16, "Fragmented regression fixture is trivial");
            require(count(manager, fixture("daedalon", "fragmented", fragmented)) <= 16,
                    "Separate outline boxes multiplied the event budget");
            int urnStates = 0, mostUrnBoxes = 0, largestUrnBurst = 0;
            for (var urnStyle : com.oliver.daedalon.block.UrnBlock.UrnStyle.values()) {
                var urn = Registry.register(Registries.BLOCK,
                        Identifier.of("daedalon", "break_budget_probe_urn_" + urnStyle.name().toLowerCase(java.util.Locale.ROOT)),
                        new com.oliver.daedalon.block.UrnBlock(Block.Settings.copy(Blocks.STONE), urnStyle));
                for (BlockState state : urn.getStateManager().getStates()) {
                    var outline = state.getOutlineShape(null, new BlockPos(10, 70, -30));
                    mostUrnBoxes = Math.max(mostUrnBoxes, outline.getBoundingBoxes().size());
                    int emitted = count(manager, state);
                    require(emitted > 0 && emitted <= BlockBreakParticleBudget.MAX_PARTICLES,
                            "An actual urn break bypassed the total event budget: " + urnStyle + " / " + state + " / " + emitted);
                    largestUrnBurst = Math.max(largestUrnBurst, emitted);
                    urnStates++;
                }
            }
            require(urnStates == 264, "Cover every actual urn style, size, offset and facing");
            require(mostUrnBoxes > 16, "Actual urn regression must include nontrivial fragmented outlines");
            System.out.println("DAEDALON_URN_BREAK_PARTICLES_OK: " + urnStates + " actual urn states; maxBurst="
                    + largestUrnBurst + "; maxOutlineBoxes=" + mostUrnBoxes + "; same-owner extended/offset break events");
            var style = java.util.Arrays.stream(com.oliver.daedalon.block.FixedDecorBlock.Style.values())
                    .filter(com.oliver.daedalon.block.FixedDecorBlock.Style::isFinial).findFirst().orElseThrow();
            var finial = Registry.register(Registries.BLOCK, Identifier.of("daedalon", "break_budget_probe_finial"),
                    new com.oliver.daedalon.block.FinialBlock(Block.Settings.copy(Blocks.STONE), style));
            int states = 0;
            for (BlockState state : finial.getStateManager().getStates()) {
                int emitted = count(manager, state);
                require(emitted > 0 && emitted <= 16, "Finial outline hook bypassed the total event budget: " + state);
                states++;
            }
            System.out.println("DAEDALON_FINIAL_BREAK_PARTICLES_OK: " + states + " states, including fitted and slab supports");
            System.out.println("DAEDALON_BREAK_PARTICLES_OK: actual mixed-in ParticleManager; own blocks <=16; empty=0; vanilla/foreign=64; other mod loaded=" + FabricLoader.getInstance().isModLoaded("erydon"));
        } finally {
            singleton.set(null, previous);
        }
    }

    private static void checkMiningHitParticles(Counter manager) throws Exception {
        BlockPos pos = new BlockPos(10, 70, -30);
        HitWorld world = allocate(HitWorld.class);
        Field particleWorld = field(ParticleManager.class, "world");
        Object previous = particleWorld.get(manager);
        particleWorld.set(manager, world);
        field(ParticleManager.class, "random").set(manager, Random.create(17L));
        try {
            Block dome = Registry.register(Registries.BLOCK, Identifier.of("daedalon", "hit_particle_probe_monopteros"),
                    new MonopterosBlock(Block.Settings.copy(Blocks.STONE).dynamicBounds()));
            var part = Registry.register(Registries.BLOCK, Identifier.of("daedalon", "landing_probe_part"),
                    new MonopterosPartBlock(Block.Settings.copy(Blocks.STONE)));
            BlockState helper = part.stateForOffset(new BlockPos(1, 0, 0));
            world.state = dome.getDefaultState();
            require(LandingParticleSurface.resolve(world, pos.east(), helper) == world.state,
                    "Landing on a dome helper must send its visible material");
            world.state = Blocks.STONE.getDefaultState();
            require(LandingParticleSurface.resolve(world, pos.east(), helper) == helper,
                    "An orphan must not borrow a different block's material");
            require(LandingParticleSurface.resolve(world, pos, world.state) == world.state,
                    "Vanilla stone landing dust changed");
            for (var diameter : MonopterosBlock.Diameter.values()) {
                BlockState anchor = dome.getDefaultState().with(MonopterosBlock.DIAMETER, diameter);
                require(anchor.getOutlineShape(world, pos).isEmpty(), "The Monopteros owner cell must remain hollow");
                require(hitCount(manager, world, anchor, pos, Direction.UP) == 0,
                        "The hollow Monopteros owner emitted a mining-hit particle: " + diameter);
            }
            BlockState empty = fixture("unrelated", "empty_hit", VoxelShapes.empty());
            require(hitCount(manager, world, empty, pos, Direction.NORTH) == 0,
                    "An empty outline from another mod must also skip mining-hit particles");
            for (Direction face : Direction.values()) {
                require(hitCount(manager, world, Blocks.STONE.getDefaultState(), pos, face) == 1,
                        "An ordinary stone hit must still emit one vanilla particle: " + face);
            }
            System.out.println("DAEDALON_EMPTY_HIT_PARTICLES_OK: all three hollow Monopteros owner cells, an empty foreign outline and all six stone faces");
        } finally {
            particleWorld.set(manager, previous);
        }
    }

    private static BlockState fixture(String namespace, String name, VoxelShape shape) {
        return Registry.register(Registries.BLOCK, Identifier.of(namespace, "break_budget_probe_daedalon_" + name),
                new Block(Block.Settings.copy(Blocks.STONE).dynamicBounds()) {
                    @Override public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
                        return shape;
                    }
                }).getDefaultState();
    }

    private static int count(Counter manager, BlockState state) {
        manager.count = 0;
        manager.addBlockBreakParticles(new BlockPos(10, 70, -30), state);
        return manager.count;
    }

    private static int hitCount(Counter manager, HitWorld world, BlockState state, BlockPos pos, Direction face) {
        world.state = state;
        manager.count = 0;
        manager.addBlockBreakingParticles(pos, face);
        return manager.count;
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name); field.setAccessible(true); return field;
    }
    private static <T> T allocate(Class<T> type) throws Exception {
        Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return type.cast(((sun.misc.Unsafe) field.get(null)).allocateInstance(type));
    }
    private static final class HitWorld extends ClientWorld {
        private BlockState state;
        private HitWorld() { super(null, null, null, null, 0, 0, null, null, false, 0L); }
        @Override public BlockState getBlockState(BlockPos pos) { return state; }
    }

    private static final class Counter extends ParticleManager {
        int count;
        private Counter() { super(null, null); }
        @Override public void addParticle(Particle particle) {
            require(particle instanceof BlockDustParticle, "Break effect changed particle type");
            count++;
        }
    }
}
