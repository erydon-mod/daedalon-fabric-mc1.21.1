package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.*;
import com.oliver.daedalon.item.DaedalonDebugProperties;
import com.oliver.daedalon.options.OptionPolicy;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.Registries;
import net.minecraft.server.OperatorEntry;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.GameMode;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checks the real registered blocks and the transformed vanilla debug-stick entry points. */
public final class DebugControlGameTests {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void everyRegisteredModelExposesOnlyItsOrderedPlayerControls(TestContext context) {
        Set<Class<?>> families = new HashSet<>();
        int checked = 0;
        for (Block block : Registries.BLOCK) {
            if (!Registries.BLOCK.getId(block).getNamespace().equals("daedalon")) continue;
            BlockState state = block.getDefaultState();
            List<String> actual = controls(state);
            var options = OptionPolicy.controls(context.getWorld(), BlockPos.ORIGIN, state);
            context.assertTrue(options.stream().map(p -> p.getName()).toList().equals(actual),
                    "Options and Debug Stick disagree for " + block);
            for (var property : options) {
                var choices = OptionPolicy.choices(context.getWorld(), BlockPos.ORIGIN, state, property);
                context.assertTrue(choices.contains(state) && choices.stream().distinct().count() == choices.size(),
                        "No current choice or duplicate choices for " + block + " " + property.getName());
                if (block instanceof StatueBlock && property == StatueBlock.FACING) {
                    context.assertTrue(choices.size() == 8 && choices.stream()
                            .map(choice -> OptionPolicy.label(choice, property)).distinct().count() == 8,
                            "Eight distinct 45-degree statue poses");
                }
                if (property == LanternBlock.LIGHT) {
                    context.assertTrue(choices.stream().map(LanternBlock::light).distinct().count() == 3,
                            "A single lantern control combines lit and brightness");
                }
            }
            List<String> expected;
            if (block instanceof CapitalPartBlock || block instanceof FountainBasinPartBlock
                    || block instanceof MonopterosPartBlock || block instanceof ObeliskPartBlock || block instanceof LanternPartBlock
                    || block instanceof LanternChainBlock) expected = List.of();
            else if (block instanceof CapitalBlock) expected = List.of("size", "capital_orientation");
            else if (block instanceof FinialBlock
                    || block instanceof TwoSizeDecorBlock) expected = List.of("size");
            else if (block instanceof SizedDecorBlock) expected = List.of("size", "offset", "facing");
            else if (block instanceof StatueBlock || block instanceof UrnBlock) expected = List.of("size", "offset", "facing");
            else if (block instanceof PlinthBlock) expected = List.of("size", "offset", "facing", "waterlogged");
            else if (block instanceof LouterionBasinBlock) expected = List.of("size", "waterlogged");
            else if (block instanceof FountainBasinBlock) expected = List.of("size", "raised_base", "waterlogged");
            else if (block instanceof HedraBlock) expected = List.of("width", "orientation");
            else if (block instanceof AnthophorosBlock) expected = List.of("width", "facing", "contents");
            else if (block instanceof BenchBlock) expected = List.of("width", "facing");
            else if (block instanceof MonopterosBlock) expected = List.of("diameter");
            else if (block instanceof CorbelBlock) expected = List.of("size", "facing");
            else if (block instanceof PanelBlock) expected = List.of("size", "ceiling", "facing");
            else if (block instanceof LanternBlock) expected = List.of("size", "mount", "facing", "light");
            else if (block instanceof FriezeBlock frieze) {
                expected = frieze.style().sections() > 1 ? List.of("facing", "pattern", "manual_corner") : List.of("facing", "manual_corner");
                List<String> manual = frieze.style().sections() > 1
                        ? List.of("facing", "pattern", "manual_corner", "join") : List.of("facing", "manual_corner", "join");
                context.assertTrue(controls(state.with(FriezeBlock.MANUAL_CORNER, FriezeBlock.CornerMode.CORNER)).equals(manual),
                        "Manual frieze joins must follow facing/pattern: " + Registries.BLOCK.getId(block));
            } else if (block instanceof FacingDecorBlock || block instanceof com.oliver.daedalon.glaux.GlauxBlock) expected = List.of("facing");
            else expected = List.of();
            context.assertTrue(actual.equals(expected), "Unexpected controls for " + Registries.BLOCK.getId(block)
                    + ": expected " + expected + ", got " + actual);
            families.add(block.getClass());
            checked++;
        }
        context.assertTrue(checked > 100 && families.size() >= 16, "Audit must cover the live model registry");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void freshAndLegacySticksSelectAndEditTheSameRealUrnControls(TestContext context) {
        var world = context.getWorld();
        BlockPos pos = context.getAbsolutePos(new BlockPos(2, 2, 2));
        var player = context.createMockCreativeServerPlayerInWorld();
        world.getServer().getPlayerManager().getOpList().add(new OperatorEntry(player.getGameProfile(), 4, false));
        player.changeGameMode(GameMode.CREATIVE);
        var urn = Registries.BLOCK.stream().filter(block -> block instanceof UrnBlock).findFirst().orElseThrow();
        BlockState original = urn.getDefaultState();
        world.setBlockState(pos, original, Block.NOTIFY_ALL);
        var stick = Items.DEBUG_STICK.getDefaultStack();
        player.setStackInHand(Hand.MAIN_HAND, stick);
        var usage = new ItemUsageContext(player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false));
        Items.DEBUG_STICK.canMine(original, world, pos, player);
        context.assertTrue(TestComponents.data(stick).getString(DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT).equals("size"),
                "A fresh left-click must select the primary Size control");
        context.assertTrue(world.getBlockState(pos) == original, "Selecting a control must preserve every state value");
        Items.DEBUG_STICK.useOnBlock(usage);
        context.assertTrue(world.getBlockState(pos) == original.with(UrnBlock.SIZE, UrnBlock.UrnSize.LARGE),
                "Size must cycle medium to large through the real debug-stick entry point");
        Items.DEBUG_STICK.canMine(world.getBlockState(pos), world, pos, player);
        context.assertTrue(TestComponents.data(stick).getString(DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT).equals("offset"),
                "The next selected setting must be Offset");
        Items.DEBUG_STICK.useOnBlock(usage);
        context.assertTrue(world.getBlockState(pos).get(UrnBlock.OFFSET), "Offset false must cycle to true");

        var legacy = Items.DEBUG_STICK.getDefaultStack();
        String id = Registries.BLOCK.getId(urn).toString();
        TestComponents.debug(legacy, id, "facing");
        player.setStackInHand(Hand.MAIN_HAND, legacy);
        BlockState before = world.getBlockState(pos);
        Items.DEBUG_STICK.useOnBlock(new ItemUsageContext(player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false)));
        context.assertTrue(world.getBlockState(pos) == before.with(UrnBlock.FACING, Direction.EAST),
                "A legacy per-block Facing selection must remain selected and cycle north to east");
        context.assertTrue(TestComponents.data(legacy).getString(DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT).equals("facing")
                        && TestComponents.selected(legacy, id).equals("facing"),
                "Both current shared and legacy vanilla selections must remain readable");
        world.removeBlock(pos, false);
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void friezeManualCornerCyclesFacesWithTheDebugStick(TestContext context) {
        var world = context.getWorld();
        BlockPos pos = context.getAbsolutePos(new BlockPos(3, 2, 3));
        var player = context.createMockCreativeServerPlayerInWorld();
        world.getServer().getPlayerManager().getOpList().add(new OperatorEntry(player.getGameProfile(), 4, false));
        player.changeGameMode(GameMode.CREATIVE);

        for (FriezeBlock.Style style : FriezeBlock.Style.values()) {
            Block block = Registries.BLOCK.stream()
                    .filter(candidate -> candidate instanceof FriezeBlock frieze && frieze.style() == style)
                    .findFirst().orElseThrow();
            var stick = Items.DEBUG_STICK.getDefaultStack();
            TestComponents.debug(stick,
                    Registries.BLOCK.getId(block).toString(), FriezeBlock.MANUAL_CORNER.getName());
            player.setStackInHand(Hand.MAIN_HAND, stick);
            var usage = new ItemUsageContext(player, Hand.MAIN_HAND,
                    new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false));

            BlockState straight = block.getDefaultState();
            world.setBlockState(pos, straight, Block.NOTIFY_ALL);
            Items.DEBUG_STICK.useOnBlock(usage);
            context.assertTrue(world.getBlockState(pos) == straight.with(FriezeBlock.MANUAL_CORNER, FriezeBlock.CornerMode.CORNER),
                    "Manual Corner must still lock a straight frieze");
            Items.DEBUG_STICK.useOnBlock(usage);
            context.assertTrue(world.getBlockState(pos) == straight, "A straight frieze must unlock again");
            world.removeBlock(pos, false);

            for (Direction facing : Direction.Type.HORIZONTAL) {
                for (FriezeBlock.Join join : FriezeBlock.Join.values()) {
                    if (join == FriezeBlock.Join.STRAIGHT) continue;
                    BlockState panel = block.getDefaultState().with(FriezeBlock.FACING, facing)
                            .with(FriezeBlock.PATTERN, style.sections() - 1);
                    BlockState corner = panel.with(FriezeBlock.JOIN, join);
                    boolean inner = join == FriezeBlock.Join.INNER_LEFT || join == FriezeBlock.Join.INNER_RIGHT;
                    Direction side = join.left ? facing.rotateYClockwise() : facing.rotateYCounterclockwise();
                    BlockPos back = pos.offset(facing.getOpposite());
                    BlockPos wall = inner ? pos.offset(side) : back.offset(side);
                    if (inner) world.setBlockState(back, Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);
                    world.setBlockState(wall, Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);
                    world.setBlockState(pos, panel, Block.NOTIFY_ALL);

                    for (int arm = 0; arm < 2; arm++) {
                        BlockPos neighbor = pos.offset(FriezeBlock.armEdge(corner, arm));
                        world.setBlockState(neighbor, panel.with(FriezeBlock.FACING, FriezeBlock.armFacing(corner, arm))
                                .with(FriezeBlock.MANUAL_CORNER, FriezeBlock.CornerMode.CORNER), Block.NOTIFY_ALL);
                    }

                    for (FriezeBlock.CornerMode mode : List.of(FriezeBlock.CornerMode.FIRST_FACE,
                            FriezeBlock.CornerMode.SECOND_FACE, FriezeBlock.CornerMode.CORNER)) {
                        Items.DEBUG_STICK.useOnBlock(usage);
                        BlockState placed = world.getBlockState(pos);
                        context.assertTrue(placed == corner.with(FriezeBlock.MANUAL_CORNER, mode),
                                style + " " + facing + " " + join + " did not select " + mode);
                        var encoded = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, placed).result().orElseThrow();
                        context.assertTrue(BlockState.CODEC.parse(NbtOps.INSTANCE, encoded).result().orElseThrow() == placed,
                                "The selected frieze face did not survive serialization");

                        for (int arm = 0; arm < 2; arm++) {
                            Direction edge = FriezeBlock.armEdge(corner, arm);
                            BlockPos neighborPos = pos.offset(edge);
                            BlockState neighbor = world.getBlockState(neighborPos);
                            int neighborArm = FriezeBlock.armEdge(neighbor, 0) == edge.getOpposite() ? 0 : 1;
                            boolean visible = arm == 0 ? mode != FriezeBlock.CornerMode.SECOND_FACE
                                    : mode != FriezeBlock.CornerMode.FIRST_FACE;
                            context.assertTrue(FriezeBlock.connected(world, neighborPos, neighbor, neighborArm) == visible,
                                    "A neighboring frieze connected to the wrong face");
                            if (!inner) {
                                context.assertTrue(outsideArmCollides(world, pos, placed, arm, style.depth()) == visible,
                                        "Outside collision did not follow the selected face: " + placed + " arm " + arm);
                            }
                        }

                        if (inner && mode != FriezeBlock.CornerMode.CORNER) {
                            Direction face = mode == FriezeBlock.CornerMode.FIRST_FACE
                                    ? facing : FriezeBlock.secondaryFacing(corner);
                            BlockState flat = panel.with(FriezeBlock.FACING, face)
                                    .with(FriezeBlock.MANUAL_CORNER, FriezeBlock.CornerMode.CORNER);
                            context.assertTrue(placed.getCollisionShape(world, pos) == flat.getCollisionShape(world, pos),
                                    "An inside face kept the hidden arm's collision");
                        }
                    }

                    player.setSneaking(true);
                    Items.DEBUG_STICK.useOnBlock(usage);
                    player.setSneaking(false);
                    world.removeBlock(wall, false);
                    context.assertTrue(world.getBlockState(pos) == corner.with(FriezeBlock.MANUAL_CORNER, FriezeBlock.CornerMode.SECOND_FACE),
                            "Reverse cycling or a neighbor edit lost the selected face");
                    world.removeBlock(pos, false);
                    world.removeBlock(back, false);
                    for (int arm = 0; arm < 2; arm++) world.removeBlock(pos.offset(FriezeBlock.armEdge(corner, arm)), false);
                }
            }
        }
        context.complete();
    }

    private static boolean outsideArmCollides(BlockView world, BlockPos pos, BlockState state, int arm, double depth) {
        // Sample well inside this half of the mitre and away from the dividing line.
        Vec3d end = Vec3d.of(FriezeBlock.armEdge(state, arm).getVector());
        Vec3d otherEnd = Vec3d.of(FriezeBlock.armEdge(state, 1 - arm).getVector());
        Vec3d sample = new Vec3d(0.5, 0.5, 0.5)
                .add(end.multiply(0.5 - depth * 0.2))
                .add(otherEnd.multiply(0.5 - depth * 0.8));
        // Some reliefs are thinner at mid-height. A vertical ray tests the selected arm across its full carved profile.
        return state.getCollisionShape(world, pos).raycast(Vec3d.of(pos).add(sample).add(0, 1, 0),
                Vec3d.of(pos).add(sample).add(0, -1, 0), pos) != null;
    }

    private static List<String> controls(BlockState state) {
        return DaedalonDebugProperties.ordered(state).stream().map(property -> property.getName()).toList();
    }
}
