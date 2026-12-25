package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.CapitalBlock;
import com.oliver.daedalon.block.CapitalPartBlock;
import com.oliver.daedalon.block.DecorAssemblyShapes;
import com.oliver.daedalon.block.FountainBasinPartBlock;
import com.oliver.daedalon.block.LanternPartBlock;
import com.oliver.daedalon.block.MonopterosBlock;
import com.oliver.daedalon.block.MonopterosPartBlock;
import com.oliver.daedalon.block.ObeliskPartBlock;
import com.oliver.daedalon.block.SizedDecorBlock;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.registry.Registries;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.EmptyBlockView;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.EnumSet;
import java.util.Set;

/** Exercise the registered Minecraft shapes, including all materials, supported settings and helper states. */
public final class DecorCatalogueShapeGameTests implements FabricGameTest {
    private static final BlockPos ORIGIN = BlockPos.ORIGIN;
    private static final EmptyBlockView VIEW = EmptyBlockView.INSTANCE;

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void everyRegisteredStateHasQueryableGeometry(TestContext context) {
        Set<VoxelShape> sampled = Collections.newSetFromMap(new IdentityHashMap<>());
        int blocks = 0, states = 0;
        for (Block block : Registries.BLOCK) {
            if (!Registries.BLOCK.getId(block).getNamespace().equals("daedalon")) continue;
            blocks++;
            for (BlockState state : block.getStateManager().getStates()) {
                states++;
                VoxelShape outline = state.getOutlineShape(VIEW, ORIGIN, ShapeContext.absent());
                VoxelShape collision = state.getCollisionShape(VIEW, ORIGIN, ShapeContext.absent());
                // Multipart helpers have no owner in an empty view; hollow dome anchors may also be empty.
                if (outline.isEmpty() != collision.isEmpty())
                    throw new AssertionError("Unexpected collision/outline mismatch in an empty view: " + state);
                if (outline.isEmpty() && !expectedEmptyOwner(block))
                    throw new AssertionError("Decoration has no shape: " + state);
                sample(state, outline, sampled);
                sample(state, collision, sampled);
                // Minecraft's raycast shape can be empty; it supplies an optional hit-face override.
                sample(state, state.getRaycastShape(VIEW, ORIGIN), sampled);
            }
        }
        if (blocks == 0 || sampled.isEmpty()) throw new AssertionError("Empty decor registry");
        System.out.printf("DAEDALON_CATALOGUE_SHAPES blocks=%d states=%d distinct_shapes=%d%n", blocks, states, sampled.size());
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void fittedCapitalsFollowTheirCarvingBelowAndBesideTheOwner(TestContext context) {
        var checked = EnumSet.noneOf(CapitalBlock.Style.class);
        for (var block : Registries.BLOCK) {
            if (!(block instanceof CapitalBlock capital) || !checked.add(capital.style())) continue;
            for (var state : capital.getStateManager().getStates()) {
                Box extent = DecorAssemblyShapes.bounds(VIEW, ORIGIN, state);
                var support = CapitalBlock.geometrySupport(state);
                double lowest = Double.POSITIVE_INFINITY, highest = Double.NEGATIVE_INFINITY;
                double wallGap = Double.POSITIVE_INFINITY;
                for (int x = (int)Math.floor(extent.minX); x < Math.ceil(extent.maxX); x++) {
                    for (int z = (int)Math.floor(extent.minZ); z < Math.ceil(extent.maxZ); z++) {
                        for (int y = (int)Math.floor(extent.minY); y < Math.ceil(extent.maxY); y++) {
                            var part = DecorAssemblyShapes.part(VIEW, ORIGIN, state, x, y, z, false);
                            if (part.isEmpty()) continue;
                            Box local = part.getBoundingBox();
                            if (local.minX < -1e-6 || local.minY < -1e-6 || local.minZ < -1e-6
                                    || local.maxX > 1.000001 || local.maxY > 1.000001 || local.maxZ > 1.000001)
                                throw new AssertionError("Capital piece escaped its cell: " + state);
                            lowest = Math.min(lowest, y + local.minY);
                            highest = Math.max(highest, y + local.maxY);
                            wallGap = Math.min(wallGap, switch (support) {
                                case PILASTER_NORTH -> 1 - (z + local.maxZ);
                                case PILASTER_EAST -> x + local.minX;
                                case PILASTER_SOUTH -> z + local.minZ;
                                case PILASTER_WEST -> 1 - (x + local.maxX);
                                default -> 0; // Full forms, including Large fallbacks, have no wall.
                            });
                        }
                    }
                }
                double top = state.get(CapitalBlock.SIZE) == CapitalBlock.Size.DOUBLE ? 2 : 1;
                double bottom = support.isPilaster() ? 0 : Math.min(0, top * (1 - capital.fitScale(state)));
                if (Math.abs(highest - top) > .001 || Math.abs(lowest - bottom) > .001)
                    throw new AssertionError("Physical capital no longer fits its rendered top and shaft: " + state);
                if (Math.abs(wallGap) > .001) throw new AssertionError("Capital backing is not flush: " + state);
            }
        }
        if (checked.size() != CapitalBlock.Style.values().length) throw new AssertionError("Missing registered capital style");
        context.complete();
    }

    private static boolean expectedEmptyOwner(Block block) {
        return block instanceof CapitalPartBlock || block instanceof ObeliskPartBlock
                || block instanceof LanternPartBlock || block instanceof MonopterosPartBlock
                || block instanceof FountainBasinPartBlock || block instanceof MonopterosBlock
                || block instanceof SizedDecorBlock;
    }

    private static void sample(BlockState state, VoxelShape shape, Set<VoxelShape> visited) {
        if (shape.isEmpty() || !visited.add(shape)) return;
        Box bounds = shape.getBoundingBox();
        Box first = shape.getBoundingBoxes().get(0);
        Vec3d mid = first.getCenter();
        Vec3d start = new Vec3d(bounds.minX - 1, mid.y, mid.z);
        Vec3d end = new Vec3d(bounds.maxX + 1, mid.y, mid.z);
        if (shape.raycast(start, end, ORIGIN) == null) throw new AssertionError("Missed occupied mesh: " + state);
    }
}
