package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.CapitalBlock;
import com.oliver.daedalon.block.CapitalPartBlock;
import com.oliver.daedalon.block.FountainBasinPartBlock;
import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.block.LanternPartBlock;
import com.oliver.daedalon.block.LouterionBasinBlock;
import com.oliver.daedalon.block.MonopterosPartBlock;
import com.oliver.daedalon.block.ObeliskPartBlock;
import com.oliver.daedalon.block.SizedDecorBlock;
import com.oliver.daedalon.block.TwoSizeDecorBlock;
import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import com.oliver.daedalon.item.DaedalonBlockPick;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.item.AutomaticItemPlacementContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public final class PropertyPickGameTests {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void allHelperFamiliesPreserveContainersInBothPlacementOrders(TestContext test) {
        var world = test.getWorld();
        var player = test.createMockCreativeServerPlayerInWorld();
        var anchor = test.getAbsolutePos(new BlockPos(6, 92, 6));
        var families = List.of(
                state("aganite_tuscan_capital").with(CapitalBlock.SIZE, CapitalBlock.Size.DOUBLE),
                state("glacium_aged_gothic_lantern").with(LanternBlock.MOUNT, LanternBlock.Mount.WALL),
                state("aganite_louterion_basin").with(LouterionBasinBlock.SIZE, TwoSizeDecorBlock.Size.LARGE),
                state("aganite_pege_fountain").with(LouterionBasinBlock.SIZE, TwoSizeDecorBlock.Size.LARGE),
                state("aganite_gothic_fountain_basin").with(FountainBasinBlock.SIZE, FountainBasinBlock.Size.LARGE),
                state("bronze_monopteros_dome"),
                state("aganite_obeliskos_monument").with(SizedDecorBlock.SIZE, SizedDecorBlock.Size.LARGE));
        for (var owner : families) {
            world.setBlockState(anchor, owner, Block.NOTIFY_ALL);
            var decoration = DaedalonBlockPick.pick(world, anchor, world.getBlockState(anchor), true);
            var cell = BlockPos.stream(anchor.add(-4, -1, -4), anchor.add(4, 8, 4))
                    .filter(p -> helper(world.getBlockState(p)) && world.isAir(p.east()))
                    .findFirst().orElseThrow().toImmutable();
            var support = cell.east();
            world.setBlockState(support, Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);
            player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Blocks.CHEST));
            var hit = new BlockHitResult(Vec3d.ofCenter(support).add(-0.5, 0, 0), Direction.WEST, support, false);
            var use = new ItemUsageContext(player, Hand.MAIN_HAND, hit);
            test.assertTrue(player.getMainHandStack().useOnBlock(use).isAccepted()
                    && world.getBlockState(cell).isOf(Blocks.CHEST), "Adjacent-face placement must fill a helper of " + owner);
            var chest = (ChestBlockEntity) world.getBlockEntity(cell);
            chest.setStack(0, new ItemStack(Items.DIAMOND, 7));
            test.assertTrue(world.getBlockState(anchor).isOf(owner.getBlock()), "Replacing a helper removed " + owner);
            world.removeBlock(anchor, false);
            test.assertTrue(place(world, anchor, decoration), "The sized item could not be placed beside a chest: " + owner);
            test.assertTrue(world.getBlockState(anchor).isOf(owner.getBlock()) && world.getBlockEntity(cell) == chest
                    && chest.getStack(0).isOf(Items.DIAMOND) && chest.getStack(0).getCount() == 7,
                    "A decoration placed after a chest must preserve its inventory: " + owner);
            world.removeBlock(anchor, false);
            test.assertTrue(world.getBlockEntity(cell) == chest && chest.getStack(0).getCount() == 7,
                    "Removing a decoration changed the player's chest: " + owner);
            chest.clear();
            world.removeBlock(cell, false);
            world.removeBlock(support, false);
        }
        test.complete();
    }

    private static boolean helper(BlockState state) {
        var block = state.getBlock();
        return block instanceof CapitalPartBlock || block instanceof LanternPartBlock
                || block instanceof FountainBasinPartBlock || block instanceof ObeliskPartBlock
                || block instanceof MonopterosPartBlock;
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void crossingCapitalsKeepTheirOwnHelpersDuringEdits(TestContext test) {
        var world = test.getWorld();
        var west = test.getAbsolutePos(new BlockPos(5, 98, 5));
        var east = west.add(1, 0, -1);
        var shared = west.east();
        var capital = state("aganite_tuscan_capital").with(CapitalBlock.SIZE, CapitalBlock.Size.DOUBLE);
        for (var first : List.of(west, east)) {
            var second = first.equals(west) ? east : west;
            world.setBlockState(first, capital, Block.NOTIFY_ALL);
            world.setBlockState(second, capital, Block.NOTIFY_ALL);
            CapitalPartBlock.repairOffsets(world, second);
            for (var part : List.of(shared, shared.up())) {
                test.assertTrue(CapitalPartBlock.isOwnedBy(world.getBlockState(part), part, first),
                        "The second capital stole a helper from the first capital");
            }
            world.removeBlock(second, false);
            test.assertTrue(CapitalPartBlock.isOwnedBy(world.getBlockState(shared), shared, first),
                    "Removing a crossing capital damaged its neighbour");
            world.removeBlock(first, false);
        }
        test.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void legacyObeliskHelpersDoNotBreakTheTaperedMonument(TestContext test) {
        var world = test.getWorld();
        var anchor = test.getAbsolutePos(new BlockPos(3, 104, 3));
        var large = state("aganite_obeliskos_monument").with(SizedDecorBlock.SIZE, SizedDecorBlock.Size.LARGE);
        world.setBlockState(anchor, large, Block.NOTIFY_ALL);
        var pos = anchor.add(1, 4, 0);
        var helper = com.oliver.daedalon.registry.ModBlocks.obeliskosPart().stateForOffset(pos.subtract(anchor));
        world.setBlockState(pos, helper, Block.NOTIFY_ALL);
        test.assertTrue(ObeliskPartBlock.resolveAnchorPos(world, pos, helper) == null,
                "An obsolete cell outside the taper must not select a monument");
        helper.getBlock().onBreak(world, pos, helper, test.createMockCreativeServerPlayerInWorld());
        test.assertTrue(world.getBlockState(anchor) == large, "Mining an obsolete cell removed the monument");
        test.assertTrue(place(world, pos, new ItemStack(Blocks.STONE)), "Old helper blocked a new placement");
        world.setBlockState(pos, helper, Block.NOTIFY_ALL);
        world.setBlockState(anchor, large.with(SizedDecorBlock.FACING, Direction.EAST), Block.NOTIFY_ALL);
        test.assertTrue(world.isAir(pos), "Refreshing the monument must clear obsolete owned cells");
        world.removeBlock(anchor, false);
        test.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void pickMountedLanternFromItsLowerCell(TestContext test) {
        ServerWorld world = test.getWorld();
        BlockPos src = test.getAbsolutePos(new BlockPos(2, 46, 2));
        BlockPos dst = src.up(8);
        world.removeBlock(src, false);
        world.removeBlock(dst, false);
        BlockState mounted = LanternBlock.withLight(state("glacium_aged_gothic_lantern"), LanternBlock.Light.LOW)
                .with(LanternBlock.MOUNT, LanternBlock.Mount.WALL).with(LanternBlock.FACING, Direction.WEST);
        world.setBlockState(src, mounted, Block.NOTIFY_ALL);
        BlockState helper = world.getBlockState(src.down());
        test.assertTrue(helper.getBlock() instanceof LanternPartBlock, "Wall lantern needs a lower helper");
        ItemStack plain = DaedalonBlockPick.pick(world, src.down(), helper, false);
        test.assertTrue(plain.isOf(mounted.getBlock().asItem()) && plain.getComponentChanges().isEmpty(), "Middle pick should be a plain lantern");
        ItemStack copy = DaedalonBlockPick.pick(world, src.down(), helper, true);
        world.setBlockState(dst.down(), Blocks.OBSIDIAN.getDefaultState());
        test.assertTrue(place(world, dst, copy.copy()) && world.getBlockState(dst) == mounted,
                "Copied lantern mount and facing must survive beside an obstruction");
        world.removeBlock(dst, false);
        test.assertTrue(world.getBlockState(dst.down()).isOf(Blocks.OBSIDIAN), "Lantern placement or removal changed the neighbour");
        world.removeBlock(dst.down(), false);
        test.assertTrue(place(world, dst, copy), "Could not place copied lantern in open space");
        test.assertTrue(world.getBlockState(dst) == mounted && LanternPartBlock.isOwnedBy(world.getBlockState(dst.down()), dst.down(), dst),
                "Placed lantern lost its facing, wall mount, brightness or helper");
        test.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void copyAssembledFountainFromItsRim(TestContext test) {
        ServerWorld world = test.getWorld();
        BlockPos src = test.getAbsolutePos(new BlockPos(2, 67, 2));
        BlockPos dst = src.up(12);
        world.removeBlock(src, false);
        world.removeBlock(dst, false);
        BlockState basin = state("aganite_" + FountainBasinBlock.Style.values()[0].idSuffix());
        BlockState plinth = state("aganite_astragalos_plinth");
        world.setBlockState(src, basin, Block.NOTIFY_ALL);
        FountainBasinBlockEntity source = (FountainBasinBlockEntity)world.getBlockEntity(src);
        for (int i = 0; i < 3; i++) source.addPlinthUse(plinth);
        test.assertTrue(source.bowlCount() == 2, "Fountain fixture must have two bowls");
        BlockPos rim = BlockPos.stream(src.add(-3, 0, -3), src.add(3, 0, 3))
                .filter(p -> FountainBasinPartBlock.isOwnedBy(world.getBlockState(p), p, src))
                .findFirst().orElseThrow().toImmutable();
        ItemStack plain = DaedalonBlockPick.pick(world, rim, world.getBlockState(rim), false);
        test.assertTrue(plain.getComponentChanges().isEmpty() && plain.isOf(basin.getBlock().asItem()), "Plain pick from rim must give a clean basin");
        ItemStack copy = DaedalonBlockPick.pick(world, rim, world.getBlockState(rim), true);
        BlockPos highest = BlockPos.stream(src, src.up(16)).filter(p -> FountainBasinPartBlock.isOwnedBy(world.getBlockState(p), p, src))
                .map(BlockPos::toImmutable).max(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
        BlockPos upper = dst.add(highest.subtract(src));
        world.setBlockState(upper, Blocks.OBSIDIAN.getDefaultState());
        test.assertTrue(place(world, dst, copy.copy()), "Copied fountain assembly must fit around existing masonry");
        FountainBasinBlockEntity mixed = (FountainBasinBlockEntity)world.getBlockEntity(dst);
        test.assertTrue(mixed.plinthState() == source.plinthState() && mixed.bowlCount() == 2,
                "Overlapping a neighbouring block changed the copied components");
        world.removeBlock(dst, false);
        test.assertTrue(world.getBlockState(upper).isOf(Blocks.OBSIDIAN), "Fountain removal removed a foreign block");
        world.removeBlock(upper, false);
        test.assertTrue(place(world, dst, copy), "Copied fountain did not place");
        FountainBasinBlockEntity result = (FountainBasinBlockEntity)world.getBlockEntity(dst);
        test.assertTrue(result.plinthState() == source.plinthState() && result.bowlCount() == 2, "Lost fountain plinth or bowls");
        test.assertTrue(FountainBasinPartBlock.isOwnedBy(world.getBlockState(upper), upper, dst), "Upper helper did not follow the copied bowls");
        test.complete();
    }

    private static BlockState state(String id) {
        return Registries.BLOCK.get(Identifier.of("daedalon", id)).getDefaultState();
    }

    private static boolean place(ServerWorld world, BlockPos pos, ItemStack stack) {
        return ((BlockItem)stack.getItem()).place(new AutomaticItemPlacementContext(world, pos, Direction.NORTH, stack, Direction.UP)).isAccepted();
    }
}
