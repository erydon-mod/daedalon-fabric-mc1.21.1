package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.FriezeBlock;
import com.oliver.daedalon.registry.ModBlocks;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.EmptyBlockView;

public final class FriezeSupportGameTests {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void sideSupportUsesSavedGeometryWithoutQueryingNeighbours(TestContext context) {
        // Looking up a neighbouring cornice here would ask for frieze support again.
        BlockView noReads = new BlockView() {
            @Override public BlockState getBlockState(BlockPos pos) { throw new AssertionError("Side support queried a block"); }
            @Override public BlockEntity getBlockEntity(BlockPos pos) { throw new AssertionError("Side support queried a block entity"); }
            @Override public FluidState getFluidState(BlockPos pos) { throw new AssertionError("Side support queried a fluid"); }
            @Override public int getHeight() { return 384; }
            @Override public int getBottomY() { return -64; }
        };
        BlockPos pos = new BlockPos(-17, 70, 16);
        for (FriezeBlock.Style style : FriezeBlock.Style.values()) {
            Block block = ModBlocks.blocks().stream()
                    .filter(candidate -> candidate instanceof FriezeBlock frieze && frieze.style() == style)
                    .findFirst().orElseThrow();
            for (BlockState state : block.getStateManager().getStates()) {
                BlockState saved = state.get(FriezeBlock.MANUAL_CORNER) == FriezeBlock.CornerMode.AUTOMATIC
                        ? state.with(FriezeBlock.MANUAL_CORNER, FriezeBlock.CornerMode.CORNER) : state;
                var isolatedShape = saved.getCollisionShape(EmptyBlockView.INSTANCE, pos);
                context.assertTrue(!VoxelShapes.matchesAnywhere(state.getSidesShape(noReads, pos), isolatedShape,
                                BooleanBiFunction.NOT_SAME),
                        "Side support lost the saved join, visible arms or profile phase for " + state);
                for (Direction face : Direction.values()) {
                    context.assertTrue(state.isSideSolidFullSquare(noReads, pos, face) == Block.isFaceFullSquare(isolatedShape, face),
                            "Full side support differed from the isolated panel on " + face + " for " + state);
                }
            }
        }
        context.complete();
    }
}
