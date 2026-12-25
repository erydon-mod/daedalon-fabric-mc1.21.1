package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.DecorBuilderTarget;
import com.oliver.daedalon.block.DecorOverhangs;
import com.oliver.daedalon.block.FinialBlock;
import com.oliver.daedalon.block.FinialRaycast;
import com.oliver.daedalon.block.SizedDecorBlock;
import com.oliver.daedalon.block.UrnBlock;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.Registries;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

import java.util.Collections;
import java.util.IdentityHashMap;

public final class DecorBuilderTargetGameTests {
    private static final BlockPos OWNER = new BlockPos(-1, 72, 15);

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void shiftedOwnerCannotSelectThroughStoneOrLeaveAPhantomTarget(TestContext context) {
        var world = context.getWorld();
        var owner = context.getAbsolutePos(new BlockPos(3, 33, 3));
        var urn = Registries.BLOCK.stream().filter(UrnBlock.class::isInstance)
                .map(block -> block.getDefaultState().with(UrnBlock.SIZE, UrnBlock.UrnSize.SMALL)
                        .with(UrnBlock.FACING, Direction.EAST).with(UrnBlock.OFFSET, true))
                .filter(state -> state.getOutlineShape(world, owner).getMin(Direction.Axis.X) > 1)
                .findFirst().orElseThrow();
        var shape = urn.getOutlineShape(world, owner);
        var aim = Vec3d.of(owner).add(shape.getBoundingBoxes().get(0).getCenter());
        var start = aim.add(-4, 0, 0);
        var east = new Vec3d(1, 0, 0);
        var projected = shape.raycast(start, aim, owner);
        context.assertTrue(projected != null, "Expected a projected urn outline");
        world.setBlockState(owner, urn);
        try {
            world.setBlockState(owner.east(), Blocks.STONE.getDefaultState());
            var blocked = DecorBuilderTarget.resolve(world, start, east, projected);
            context.assertTrue(blocked.getBlockPos().equals(owner.east()), "Picked the urn through a solid face");
            world.removeBlock(owner.east(), false);
            var above = aim.add(0, 4, 0);
            var down = new Vec3d(0, -1, 0);
            var miss = BlockHitResult.createMissed(aim, Direction.DOWN, BlockPos.ofFloored(aim));
            var exposed = DecorBuilderTarget.resolve(world, above, down, miss);
            context.assertTrue(exposed.getBlockPos().equals(owner), "Missed exposed urn");
            var tied = exposed.withBlockPos(owner.east());
            context.assertTrue(DecorBuilderTarget.resolve(world, above, down, tied) == tied, "Replaced a tied resident");
            world.removeBlock(owner, false);
            context.assertTrue(DecorBuilderTarget.resolve(world, above, down, miss) == miss, "Removed urn still selectable");
        } finally {
            world.removeBlock(owner.east(), false);
            world.removeBlock(owner, false);
        }
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void everyOffsetPoseCanBeTargetedFromOutsideItsOwnerCell(TestContext context) {
        var view = new SingleOwnerView();
        var models = Collections.newSetFromMap(new IdentityHashMap<VoxelShape, Boolean>());
        int blocks = 0, poses = 0, overhangs = 0;
        for (var block : Registries.BLOCK) {
            if (!Registries.BLOCK.getId(block).getNamespace().equals("daedalon")) continue;
            if (block.getStateManager().getProperty("offset") == null && !(block instanceof FinialBlock)) continue;
            blocks++;
            var base = block.getDefaultState();
            context.assertTrue(DecorOverhangs.candidate(base), "Missing offset block in the index: " + base);
            // Finishes of the same design share the same cached shapes and poses.
            if (!models.add(base.getOutlineShape(view, OWNER))) continue;
            for (var state : block.getStateManager().getStates()) {
                view.set(state);
                var shape = block instanceof SizedDecorBlock ? SizedDecorBlock.fullShape(state)
                        : state.getOutlineShape(view, OWNER);
                if (checkTarget(view, shape)) overhangs++;
                poses++;
            }
        }
        context.assertTrue(overhangs > 0 && poses > overhangs, "Expected overhanging and in-cell poses");
        System.out.printf("DAEDALON_BUILDER_TARGETS blocks=%d models=%d poses=%d overhangs=%d%n",
                blocks, models.size(), poses, overhangs);
        context.complete();
    }

    private static boolean checkTarget(SingleOwnerView view, VoxelShape shape) {
        var boxes = shape.getBoundingBoxes();
        Vec3d aim = boxes.get(0).getCenter();
        Direction direction = Direction.DOWN;
        boolean outside = false;
        // Aim parallel to the owner's face through a real protruding box. The ray
        // never enters the owner's cell, so a cell-only picker would miss it.
        search:
        for (var axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z, Direction.Axis.Y}) {
            for (var box : boxes) {
                double min = box.getMin(axis), max = box.getMax(axis);
                if (min < -1e-6) max = Math.min(max, 0);
                else if (max > 1 + 1e-6) min = Math.max(min, 1);
                else continue;
                aim = box.getCenter().withAxis(axis, (min + max) / 2);
                if (axis == Direction.Axis.Y) direction = Direction.EAST;
                outside = true;
                break search;
            }
        }
        Vec3d ray = Vec3d.of(direction.getVector());
        Vec3d start = Vec3d.of(OWNER).add(aim).subtract(ray.multiply(8));
        Vec3d end = start.add(ray.multiply(64));
        var expected = shape.raycast(start, end, OWNER);
        if (expected == null) throw new AssertionError("Fixture missed occupied geometry: " + view.state);
        var original = outside ? BlockHitResult.createMissed(end, direction, BlockPos.ofFloored(end)) : expected;
        var hit = DecorBuilderTarget.resolve(view, start, ray, original);
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(OWNER)
                || hit.getPos().squaredDistanceTo(expected.getPos()) > 1e-10) {
            throw new AssertionError("Wrong Builder target for " + view.state + " from " + start
                    + " toward " + direction + ", expected " + expected + ", got " + hit);
        }
        return outside;
    }

    /** The owner can change pose at a chunk boundary without placing helpers in the surrounding air. */
    private static final class SingleOwnerView implements BlockView, FinialRaycast.IndexedWorld {
        private FinialRaycast.Index index = new FinialRaycast.Index();
        private BlockState state = Blocks.AIR.getDefaultState();

        void set(BlockState next) {
            state = next;
            FinialRaycast.update(this, OWNER, state);
        }

        @Override public FinialRaycast.Index daedalon$index(boolean create) { return index; }
        @Override public void daedalon$clearIndex() { index = new FinialRaycast.Index(); }
        @Override public BlockState getBlockState(BlockPos pos) { return OWNER.equals(pos) ? state : Blocks.AIR.getDefaultState(); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public int getHeight() { return 384; }
        @Override public int getBottomY() { return -64; }
    }
}
