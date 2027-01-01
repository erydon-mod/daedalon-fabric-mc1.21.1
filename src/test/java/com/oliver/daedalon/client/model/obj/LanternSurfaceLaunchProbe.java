package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.LanternBlock;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

/** Optional headless replay of actual baked meshes, including fragments split at the atlas seams. */
public final class LanternSurfaceLaunchProbe implements PreLaunchEntrypoint {
    @Override public void onPreLaunch() {
        try {
            SharedConstants.createGameVersion();
            Bootstrap.initialize();
            if (RendererAccess.INSTANCE.getRenderer() == null) {
                RendererAccess.INSTANCE.registerRenderer(FabricLoader.getInstance().isModLoaded("sodium")
                        ? (Renderer) Class.forName("net.caffeinemc.mods.sodium.client.render.frapi.SodiumRenderer").getField("INSTANCE").get(null)
                        : IndigoRenderer.INSTANCE);
            }
            System.out.println("Testing lanterns with " + RendererAccess.INSTANCE.getRenderer().getClass().getName());
            for (var style : LanternBlock.Style.values()) check(style);
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static void check(LanternBlock.Style style) throws Exception {
        var resources = MeshTestResources.packaged();
        var id = Identifier.of("daedalon", "models/mesh/lantern_" + style.id() + ".json");
        var definition = ObjMeshDefinition.load(resources, id);
        var mesh = ObjMeshParser.parse(resources, definition);
        var baked = ObjMeshBakedModel.bakeGeometry(definition, mesh, WorldTexturePhase.blockSurface());
        var block = Registry.register(Registries.BLOCK, Identifier.of("daedalon", "probe_" + style.id()),
                new LanternBlock(Block.Settings.copy(Blocks.STONE), style));
        var names = baked.materialNames();
        var renderer = RendererAccess.INSTANCE.getRenderer();
        var scratch = renderer.meshBuilder().getEmitter();
        int cases = 0;
        for (boolean stone : new boolean[]{true, false}) {
            // Inspect normalized coordinates immediately before the atlas sprite is applied.
            var surfaces = new LanternSurfaceEmitter(names.stream().map(n -> stone && n.equals("stone")).toList(),
                    names.indexOf("glass"), names.indexOf("flame"), q -> true);
            for (var mount : LanternBlock.Mount.values()) for (var size : LanternBlock.Size.values()) {
                for (var light : LanternBlock.Light.values()) {
                    var state = LanternBlock.withLight(block.getDefaultState(), light)
                            .with(LanternBlock.MOUNT, mount).with(LanternBlock.SIZE, size)
                            .with(LanternBlock.FACING, Direction.fromHorizontal(cases++ % 4));
                    var target = renderer.meshBuilder();
                    var context = (RenderContext) Proxy.newProxyInstance(RenderContext.class.getClassLoader(),
                            new Class<?>[]{RenderContext.class}, (p, m, args) -> target.getEmitter());
                    baked.lanternParts().emitWorldBody(state, context, BlockPos.ORIGIN, Vec3d.ZERO, surfaces);
                    int level = LanternBlock.lightLevel(state);
                    var world = (BlockRenderView) Proxy.newProxyInstance(BlockRenderView.class.getClassLoader(),
                            new Class<?>[]{BlockRenderView.class}, (p, m, args) -> switch (m.getName()) {
                                case "getBlockState" -> BlockPos.ORIGIN.equals(args[0]) ? state : Blocks.AIR.getDefaultState();
                                case "getLightLevel" -> args[0] == LightType.SKY ? 7
                                        : Math.max(0, level - ((BlockPos) args[1]).getManhattanDistance(BlockPos.ORIGIN));
                                default -> throw new AssertionError(m);
                            });
                    int[] counts = new int[2];
                    try (var lighting = DecorSurfaceLighting.acquire(world, BlockPos.ORIGIN)) {
                        target.build().forEach(quad -> {
                            if (ShaderTerrainNormalBridge.decodeObjMaterialTag(quad.tag()) != names.indexOf("stone")) return;
                            scratch.copyFrom(quad);
                            lighting.transform(scratch);
                            boolean shielded = ShaderTerrainNormalBridge.preservesBlockLight(scratch.tag());
                            counts[shielded ? 1 : 0]++;
                            for (int i = 0; i < 4; i++) {
                                assertEquals(shielded || level == 0, (scratch.lightmap(i) & 0xffff) == 0);
                                assertEquals(7 << 4, scratch.lightmap(i) >>> 16);
                                assertTrue(scratch.u(i) >= 0 && scratch.u(i) <= 1);
                                assertTrue(scratch.v(i) >= 0 && scratch.v(i) <= 1);
                            }
                        });
                    }
                    if (level == 0) {
                        assertEquals(0, counts[0], "All unlit stone must keep the external gradient");
                        assertTrue(counts[1] > 0);
                    } else {
                        assertTrue(counts[0] > 0);
                        assertEquals(stone && mount != LanternBlock.Mount.WALL, counts[1] > 0);
                    }
                }
            }
        }
        System.out.println("Lantern surface checks passed for " + style + " in " + cases + " cases");
    }
}
