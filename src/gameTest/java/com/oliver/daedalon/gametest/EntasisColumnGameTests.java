package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.EntasisColumnBlock;
import com.oliver.daedalon.block.EntasisProfile;
import com.oliver.daedalon.registry.DecorMaterial;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.registry.Registries;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;

import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

public final class EntasisColumnGameTests {
    private static final String COLUMN_ID = "daedalon:aganite_entasis_column";

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void allStoneFinishesHaveTheirOwnBlockAndItem(TestContext context) {
        var expected = new HashSet<Identifier>();
        for (DecorMaterial material : DecorMaterial.values()) {
            for (String finish : List.of("", "_aged")) {
                var id = Identifier.of("daedalon", material.id() + finish + "_entasis_column");
                Block block = Registries.BLOCK.get(id);
                context.assertTrue(block instanceof EntasisColumnBlock, "Missing entasis column " + id);
                context.assertTrue(Registries.ITEM.get(id) instanceof BlockItem item && item.getBlock() == block,
                        "Missing matching entasis column item " + id);
                expected.add(id);
            }
        }
        var actual = Registries.BLOCK.stream().filter(EntasisColumnBlock.class::isInstance)
                .map(Registries.BLOCK::getId).collect(Collectors.toSet());
        context.assertTrue(expected.size() == 54 && actual.equals(expected),
                "Entasis should register exactly one fresh and one aged column for each of 27 stones");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void itemPlacementRescalesShortShaftAndKeepsOneFoot(TestContext context) {
        EntasisColumnBlock column = column(COLUMN_ID);
        var world = context.getWorld();
        var player = context.createMockCreativeServerPlayerInWorld();
        BlockPos bottom = context.getAbsolutePos(new BlockPos(2, 2, 2));
        world.setBlockState(bottom.down(), Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);

        for (int height = 1; height <= 3; height++) {
            BlockPos support = bottom.up(height - 2);
            var hit = new BlockHitResult(Vec3d.ofCenter(support).add(0, 0.5, 0), Direction.UP, support, false);
            player.setStackInHand(Hand.MAIN_HAND, column.asItem().getDefaultStack());
            var placement = new ItemPlacementContext(player, Hand.MAIN_HAND, player.getMainHandStack(), hit);
            context.assertTrue(((BlockItem) column.asItem()).place(placement).isAccepted(),
                    "The column item should place at height " + height);
            assertStack(context, bottom, height, COLUMN_ID);
        }

        BlockState base = world.getBlockState(bottom);
        BlockState middle = world.getBlockState(bottom.up());
        BlockState top = world.getBlockState(bottom.up(2));
        double baseWidth = base.getOutlineShape(world, bottom).getBoundingBox().getLengthX();
        double middleWidth = middle.getOutlineShape(world, bottom.up()).getBoundingBox().getLengthX();
        double topWidth = top.getOutlineShape(world, bottom.up(2)).getBoundingBox().getLengthX();
        context.assertTrue(baseWidth > middleWidth && middleWidth > topWidth && baseWidth < 1,
                "The selection outline should follow the visible taper");

        var shaftCollision = middle.getCollisionShape(world, bottom.up());
        context.assertTrue(shaftCollision == top.getCollisionShape(world, bottom.up(2))
                        && shaftCollision.getBoundingBoxes().stream().allMatch(box -> box.minY == 0 && box.maxY == 1),
                "The shaft collision must use the same full-height footprint at every taper slice");
        var plinth = VoxelShapes.combine(base.getCollisionShape(world, bottom), shaftCollision,
                BooleanBiFunction.ONLY_FIRST);
        context.assertTrue(!plinth.isEmpty() && plinth.getMax(Direction.Axis.Y) == EntasisProfile.PLINTH_HEIGHT,
                "Only the foot plinth should extend beyond the straight shaft collision");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void tallShaftRecalculatesAcrossTheEightBlockLimitAndWhenSplit(TestContext context) {
        var world = context.getWorld();
        BlockPos bottom = context.getAbsolutePos(new BlockPos(2, 2, 2));
        for (int y = 0; y < 11; y++) {
            setBlock(context, bottom.up(y), COLUMN_ID);
            assertStack(context, bottom, y + 1, COLUMN_ID);
        }

        context.assertTrue(world.breakBlock(bottom.up(10), false), "Breaking the top should succeed");
        assertStack(context, bottom, 10, COLUMN_ID);

        BlockPos cut = bottom.up(4);
        setBlock(context, cut, "minecraft:stone");
        assertStack(context, bottom, 4, COLUMN_ID);
        assertStack(context, cut.up(), 5, COLUMN_ID);
        setBlock(context, cut, COLUMN_ID);
        assertStack(context, bottom, 10, COLUMN_ID);

        setBlock(context, bottom.up(5), COLUMN_ID + "[slice=0,base=true]");
        assertStack(context, bottom, 10, COLUMN_ID);
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void agedColumnsTaperIndependentlyWhenStackedOnFreshStone(TestContext context) {
        String freshId = "daedalon:glacium_entasis_column";
        String agedId = "daedalon:glacium_aged_entasis_column";
        BlockPos bottom = context.getAbsolutePos(new BlockPos(2, 2, 2));
        setBlock(context, bottom, freshId);
        setBlock(context, bottom.up(), freshId);

        BlockPos agedBottom = bottom.up(2);
        for (int y = 0; y < 9; y++) {
            setBlock(context, agedBottom.up(y), agedId);
            assertStack(context, agedBottom, y + 1, agedId);
        }
        assertStack(context, bottom, 2, freshId);

        setBlock(context, agedBottom, freshId);
        assertStack(context, bottom, 3, freshId);
        assertStack(context, agedBottom.up(), 8, agedId);
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void editorPasteReprofilesAcrossSectionsAndAfterUndo(TestContext context) {
        BlockPos bottom = context.getAbsolutePos(new BlockPos(2, 2, 2));
        BlockState one = column(COLUMN_ID).getDefaultState();
        // Axiom may write in any order. Every incoming state here has a foot.
        for (int y = 18; y >= 0; y--) setSection(context, bottom.up(y), one);
        context.assertTrue(context.getWorld().getBlockState(bottom.up(10)).get(EntasisColumnBlock.BASE),
                "Fixture must bypass the normal placement callback");
        context.runAtTick(3, () -> {
            assertStack(context, bottom, 19, COLUMN_ID);
            setSection(context, bottom.up(9), Blocks.AIR.getDefaultState());
            setSection(context, bottom.up(5), one);
        });
        context.runAtTick(6, () -> {
            assertStack(context, bottom, 9, COLUMN_ID);
            assertStack(context, bottom.up(10), 9, COLUMN_ID);
            // Pasting the cut piece back joins both stacks.
            setSection(context, bottom.up(9), one);
        });
        context.runAtTick(9, () -> {
            assertStack(context, bottom, 19, COLUMN_ID);
            context.complete();
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void editorReplacementKeepsFinishesSeparateAndRefreshesBothNeighbours(TestContext context) {
        String agedId = "daedalon:aganite_aged_entasis_column";
        BlockPos bottom = context.getAbsolutePos(new BlockPos(2, 2, 2));
        BlockState one = column(COLUMN_ID).getDefaultState();
        BlockState aged = column(agedId).getDefaultState();
        for (int y = 0; y < 8; y++) setSection(context, bottom.up(y), one);
        context.runAtTick(3, () -> {
            assertStack(context, bottom, 8, COLUMN_ID);
            setSection(context, bottom.up(2), aged);
            setSection(context, bottom.up(3), one);
            setSection(context, bottom.up(3), aged);
            setSection(context, bottom.up(7), Blocks.STONE.getDefaultState());
        });
        context.runAtTick(6, () -> {
            assertStack(context, bottom, 2, COLUMN_ID);
            assertStack(context, bottom.up(2), 2, agedId);
            assertStack(context, bottom.up(4), 3, COLUMN_ID);
            context.assertTrue(context.getWorld().getBlockState(bottom.up(7)).isOf(Blocks.STONE),
                    "Refresh must never replace a non-column block");
            setSection(context, bottom.up(4), one.with(EntasisColumnBlock.BASE, false));
        });
        context.runAtTick(9, () -> {
            assertStack(context, bottom.up(4), 3, COLUMN_ID);
            context.complete();
        });
    }

    // The no-neighbour-update and block-buffer paths in Axiom 6.2.1 use this overload.
    private static void setSection(TestContext context, BlockPos pos, BlockState state) {
        var world = context.getWorld();
        var section = world.getChunk(pos).getSection(world.getSectionIndex(pos.getY()));
        section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state, true);
    }

    private static EntasisColumnBlock column(String blockId) {
        return (EntasisColumnBlock) Registries.BLOCK.get(Identifier.of(blockId));
    }

    private static void setBlock(TestContext context, BlockPos pos, String block) {
        var world = context.getWorld();
        var server = world.getServer();
        try {
            int result = server.getCommandManager().getDispatcher().execute(
                    "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block,
                    server.getCommandSource().withWorld(world).withSilent());
            context.assertTrue(result == 1, "Expected the setblock command to succeed at " + pos);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            throw new AssertionError("Could not set block at " + pos, ex);
        }
    }

    private static void assertStack(TestContext context, BlockPos bottom, int height, String blockId) {
        EntasisColumnBlock block = column(blockId);
        int taperHeight = Math.min(8, height);
        int taperStart = height - taperHeight;
        for (int y = 0; y < height; y++) {
            BlockState state = context.getWorld().getBlockState(bottom.up(y));
            int slice = y < taperStart ? EntasisProfile.STRAIGHT : EntasisProfile.slice(taperHeight, y - taperStart);
            context.assertTrue(state.isOf(block)
                    && state.get(EntasisColumnBlock.SLICE) == slice
                    && state.get(EntasisColumnBlock.BASE) == (y == 0),
                    "Incorrect slice or foot at cell " + y + " of a " + height + "-block shaft");
        }
    }
}
