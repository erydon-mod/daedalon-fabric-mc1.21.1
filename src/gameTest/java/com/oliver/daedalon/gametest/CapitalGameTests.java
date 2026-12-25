package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.CapitalBlock;
import com.oliver.daedalon.block.CapitalOrientation;
import com.oliver.daedalon.block.CapitalPartBlock;
import com.oliver.daedalon.block.CapitalTransition;
import com.oliver.daedalon.item.DaedalonDebugProperties;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.server.OperatorEntry;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import com.mojang.authlib.GameProfile;

public final class CapitalGameTests {
    private static final class WarningPlayer extends ServerPlayerEntity {
        private ItemStack held=ItemStack.EMPTY;
        private boolean sneaking;
        private Text message;
        WarningPlayer(MinecraftServer server,ServerWorld world) {
            super(server, world, new GameProfile(java.util.UUID.randomUUID(), "capital-warning"),
                    net.minecraft.network.packet.c2s.common.SyncedClientOptions.createDefault());
        }
        @Override public boolean isCreativeLevelTwoOp() { return true; }
        @Override public boolean isSneaking() { return sneaking; }
        @Override public boolean shouldCancelInteraction() { return false; }
        @Override public ItemStack getStackInHand(Hand hand) { return held==null ? ItemStack.EMPTY : held; }
        @Override public void sendMessage(Text message,boolean overlay) { this.message=message; }
        @Override public void sendMessageToClient(Text message,boolean overlay) { this.message=message; }
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 400)
    public void allCapitalStylesCanGrowAroundEveryOccupiedCell(TestContext context) {
        var world=context.getWorld();
        BlockPos anchor=context.getAbsolutePos(new BlockPos(2,2,2));
        var player=new WarningPlayer(world.getServer(),world);
        var stick=Items.DEBUG_STICK.getDefaultStack();
        TestComponents.put(stick, DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT,"size");
        player.held=stick;
        var hit=new BlockHitResult(Vec3d.ofCenter(anchor),Direction.UP,anchor,false);
        var usage=new ItemUsageContext(player,Hand.MAIN_HAND,hit);
        int checked=0;
        for(var style:CapitalBlock.Style.values()) {
            var capital=(CapitalBlock)Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon","aganite_"+style.name().toLowerCase(java.util.Locale.ROOT)+"_capital"));
            for(int y=0;y<2;y++) for(int x=0;x<2;x++) for(int z=0;z<2;z++) {
                if(x+y+z==0) continue;
                world.setBlockState(anchor,capital.getDefaultState(),Block.NOTIFY_ALL);
                BlockPos obstruction=anchor.add(x,y,z);
                world.setBlockState(obstruction,Blocks.STONE.getDefaultState(),Block.NOTIFY_ALL);
                player.held=ItemStack.EMPTY; player.sneaking=true; player.message=null;
                context.assertTrue(capital.onUseWithItem(player.getMainHandStack(), world.getBlockState(anchor),world,anchor,player,Hand.MAIN_HAND,hit).isAccepted(),
                        "A capital must grow beside existing construction");
                context.assertTrue(player.message==null && world.getBlockState(anchor).get(CapitalBlock.SIZE)==CapitalBlock.Size.DOUBLE
                        && world.getBlockState(obstruction).isOf(Blocks.STONE),"Empty-hand growth changed the neighbour or warned");
                player.held=stick; player.sneaking=false; player.message=null;
                Items.DEBUG_STICK.useOnBlock(usage);
                Items.DEBUG_STICK.useOnBlock(usage);
                context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SIZE)==CapitalBlock.Size.DOUBLE
                        && world.getBlockState(obstruction).isOf(Blocks.STONE), "Stick resize must retain the obstacle");
                for(int py=0;py<2;py++) for(int px=0;px<2;px++) for(int pz=0;pz<2;pz++) {
                    BlockPos part=anchor.add(px,py,pz);
                    if (!part.equals(anchor) && !part.equals(obstruction))
                        context.assertTrue(com.oliver.daedalon.block.CapitalPartBlock.isOwnedBy(world.getBlockState(part),part,anchor),
                                "Every unobstructed capital cell must retain its owner");
                }
                player.held=ItemStack.EMPTY; player.sneaking=true; player.message=null;
                capital.onUseWithItem(player.getMainHandStack(), world.getBlockState(anchor),world,anchor,player,Hand.MAIN_HAND,hit);
                context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SIZE)==CapitalBlock.Size.STANDARD
                        && world.getBlockState(obstruction).isOf(Blocks.STONE) && player.message==null,
                        "Shrinking must preserve construction and remain silent");
                world.removeBlock(obstruction,false);
                world.removeBlock(anchor,false);
                checked++;
            }
        }
        context.assertTrue(checked==42,"Cover every obstructed cell in all six styles");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 400)
    public void capitalSelectionHidesOffsetsAndRepairsOldEdits(TestContext context) {
        var world=context.getWorld();
        BlockPos anchor=context.getAbsolutePos(new BlockPos(2,2,2));
        var player=context.createMockCreativeServerPlayerInWorld();
        world.getServer().getPlayerManager().getOpList().add(new OperatorEntry(player.getGameProfile(),4,false));
        player.changeGameMode(GameMode.CREATIVE);
        var stick=Items.DEBUG_STICK.getDefaultStack();
        player.setStackInHand(Hand.MAIN_HAND,stick);
        int checked=0;
        for (var style:CapitalBlock.Style.values()) {
            var capital=(CapitalBlock)Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon","aganite_"+style.name().toLowerCase(java.util.Locale.ROOT)+"_capital"));
            for (int y=0;y<2;y++) for (int x=0;x<2;x++) for (int z=0;z<2;z++)
                for (var offset:java.util.List.of(CapitalPartBlock.X,CapitalPartBlock.Y,CapitalPartBlock.Z)) {
                    world.setBlockState(anchor,capital.getDefaultState().with(CapitalBlock.SIZE,CapitalBlock.Size.DOUBLE),Block.NOTIFY_ALL);
                    BlockPos clicked=anchor.add(x,y,z);
                    if (x+y+z>0) {
                        BlockState part=world.getBlockState(clicked);
                        world.setBlockState(clicked,part.with(offset,1-part.get(offset)),Block.NOTIFY_ALL);
                        context.assertTrue(anchor.equals(CapitalPartBlock.resolveAnchorPos(world,clicked,world.getBlockState(clicked))),"Corrupt offsets must resolve the same capital");
                        context.assertTrue(!world.getBlockState(clicked).getOutlineShape(world,clicked).isEmpty(),"A corrupt helper must remain selectable");
                    }
                    TestComponents.put(stick, DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT,offset.getName());
                    TestComponents.debug(stick, "daedalon:capital_part",offset.getName());
                    for (String selected:java.util.List.of("size","capital_orientation","size","capital_orientation","size")) {
                        Items.DEBUG_STICK.canMine(world.getBlockState(clicked),world,clicked,player);
                        context.assertTrue(selected.equals(TestComponents.data(stick).getString(DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT)),"Left-click selection must expose only Size and Orientation");
                    }
                    var usage=new ItemUsageContext(player,Hand.MAIN_HAND,new BlockHitResult(Vec3d.ofCenter(clicked),Direction.UP,clicked,false));
                    Items.DEBUG_STICK.useOnBlock(usage);
                    context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SIZE)==CapitalBlock.Size.STANDARD,"Selection then update must shrink the whole capital");
                    for(int py=0;py<2;py++) for(int px=0;px<2;px++) for(int pz=0;pz<2;pz++)
                        if(px+py+pz>0) context.assertTrue(world.getBlockState(anchor.add(px,py,pz)).isAir(),"Old corrupt cells must be removed on shrink");
                    var anchorUsage=new ItemUsageContext(player,Hand.MAIN_HAND,new BlockHitResult(Vec3d.ofCenter(anchor),Direction.UP,anchor,false));
                    Items.DEBUG_STICK.useOnBlock(anchorUsage);
                    context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SIZE)==CapitalBlock.Size.DOUBLE,"Regrowing must still work after selecting at an outer cell");
                    world.setBlockState(anchor,Blocks.AIR.getDefaultState(),Block.NOTIFY_ALL);
                    checked++;
                }
        }
        context.assertTrue(checked==144,"Cover six styles, eight clicked cells and every old offset control");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void largeCapitalsCycleFromEveryOccupiedCell(TestContext context) {
        var world=context.getWorld();
        BlockPos anchor=context.getAbsolutePos(new BlockPos(2,2,2));
        var player=context.createMockCreativeServerPlayerInWorld();
        world.getServer().getPlayerManager().getOpList().add(new OperatorEntry(player.getGameProfile(),4,false));
        player.changeGameMode(GameMode.CREATIVE);
        var stick=Items.DEBUG_STICK.getDefaultStack();
        player.setStackInHand(Hand.MAIN_HAND,stick);
        int checked=0;
        for(var style:CapitalBlock.Style.values()) {
            var capital=(CapitalBlock)Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon","aganite_"+style.name().toLowerCase(java.util.Locale.ROOT)+"_capital"));
            BlockState large=capital.getDefaultState().with(CapitalBlock.SIZE,CapitalBlock.Size.DOUBLE);
            world.setBlockState(anchor,large,Block.NOTIFY_ALL);
            for(int y=0;y<2;y++) for(int x=0;x<2;x++) for(int z=0;z<2;z++) {
                BlockPos clicked=anchor.add(x,y,z);
                var usage=new ItemUsageContext(player,Hand.MAIN_HAND,new BlockHitResult(Vec3d.ofCenter(clicked),Direction.UP,clicked,false));
                TestComponents.put(stick, DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT,"capital_orientation");
                Items.DEBUG_STICK.useOnBlock(usage);
                context.assertTrue(capital.orientation(world.getBlockState(anchor))==CapitalOrientation.DIAGONAL,"Every capital cell must edit its anchor orientation");
                player.setSneaking(true); Items.DEBUG_STICK.useOnBlock(usage); player.setSneaking(false);
                context.assertTrue(capital.orientation(world.getBlockState(anchor))==CapitalOrientation.STRAIGHT,"Reverse cycle must work from the same cell");
                TestComponents.put(stick, DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT,"size");
                Items.DEBUG_STICK.useOnBlock(usage);
                context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SIZE)==CapitalBlock.Size.STANDARD,"Every capital cell must shrink its anchor");
                for(int py=0;py<2;py++) for(int px=0;px<2;px++) for(int pz=0;pz<2;pz++) {
                    if(px+py+pz>0) context.assertTrue(world.getBlockState(anchor.add(px,py,pz)).isAir(),"Shrinking must clear every owned cell");
                }
                var anchorUsage=new ItemUsageContext(player,Hand.MAIN_HAND,new BlockHitResult(Vec3d.ofCenter(anchor),Direction.UP,anchor,false));
                Items.DEBUG_STICK.useOnBlock(anchorUsage);
                context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SIZE)==CapitalBlock.Size.DOUBLE,"Small and large sizes must continue cycling");
                checked++;
            }
            world.setBlockState(anchor,Blocks.AIR.getDefaultState(),Block.NOTIFY_ALL);
        }
        context.assertTrue(checked==48,"Cover all eight cells and six capital styles");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void allCapitalsCyclePersistAndTransform(TestContext context) {
        var world = context.getWorld();
        BlockPos pos = context.getAbsolutePos(new BlockPos(2, 2, 2));
        var player = context.createMockCreativeServerPlayerInWorld();
        world.getServer().getPlayerManager().getOpList().add(new OperatorEntry(player.getGameProfile(), 4, false));
        player.changeGameMode(GameMode.CREATIVE);
        var stick = Items.DEBUG_STICK.getDefaultStack();
        player.setStackInHand(Hand.MAIN_HAND, stick);
        var usage = new ItemUsageContext(player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false));
        int count = 0;
        for (Block block : Registries.BLOCK) {
            if (!(block instanceof CapitalBlock capital)) continue;
            count++;
            int variants = capital.style() == CapitalBlock.Style.GREEK_IONIC ? 8 : 2;
            context.assertTrue(block.getStateManager().getStates().size() == variants * 2 * CapitalTransition.values().length, "Orientation, size and automatic support are the capital states");
            context.assertTrue(DaedalonDebugProperties.ordered(block.getStateManager().getProperties()).size() == 2,
                    "Only size and orientation are player controls");
            BlockState original = block.getDefaultState();
            context.assertTrue(capital.orientation(original) == CapitalOrientation.STRAIGHT, "Old appearance must be the default");
            context.assertTrue(original.get(CapitalBlock.SIZE) == CapitalBlock.Size.STANDARD, "Legacy capitals remain standard size");
            var legacy = new NbtCompound(); legacy.putString("Name", Registries.BLOCK.getId(block).toString());
            var restoredLegacy = BlockState.CODEC.parse(NbtOps.INSTANCE, legacy).result().orElseThrow();
            context.assertTrue(restoredLegacy == original, "Legacy saves without orientation must remain straight");
            world.setBlockState(pos, original, Block.NOTIFY_ALL);
            TestComponents.put(stick, DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT, "capital_orientation");
            for (int step = 1; step <= variants; step++) {
                Items.DEBUG_STICK.useOnBlock(usage);
                BlockState current = world.getBlockState(pos);
                context.assertTrue(capital.orientation(current).ordinal() == step % variants, "Debug cycle must advance in 45-degree steps");
                var saved = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, current).result().orElseThrow();
                context.assertTrue(BlockState.CODEC.parse(NbtOps.INSTANCE, saved).result().orElseThrow() == current, "Orientation must survive serialization");
                context.assertTrue(current.getCollisionShape(world, pos) == current.getCollisionShape(world, pos), "Shapes must be cached");
                var rotated = current.rotate(BlockRotation.CLOCKWISE_90);
                context.assertTrue(capital.orientation(rotated).ordinal() == (step + 2) % variants,
                        "Structure quarter-turns must keep the actual facing");
                context.assertTrue(rotated.rotate(BlockRotation.COUNTERCLOCKWISE_90) == current, "Tool rotations must round trip");
                context.assertTrue(capital.orientation(current.mirror(BlockMirror.LEFT_RIGHT)).ordinal() == Math.floorMod(4 - step, variants)
                                && capital.orientation(current.mirror(BlockMirror.FRONT_BACK)).ordinal() == Math.floorMod(-step, variants),
                        "Structure mirrors must reflect the facing across the selected axis");
                context.assertTrue(world.getBlockEntity(pos) == null, "Capital orientation must not require a block entity");
            }
            player.setSneaking(true);
            Items.DEBUG_STICK.useOnBlock(usage);
            context.assertTrue(capital.orientation(world.getBlockState(pos)).ordinal() == variants - 1, "Sneaking must reverse the cycle");
            player.setSneaking(false);
        }
        context.assertTrue(count == 324, "All six capital styles and 54 finishes must be tested");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void ionicCapitalPlacementFacesPlayerAtBothSizes(TestContext context) {
        var world = context.getWorld();
        BlockPos support = context.getAbsolutePos(new BlockPos(2, 2, 2));
        BlockPos anchor = support.up();
        world.setBlockState(support, Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);
        var player = context.createMockCreativeServerPlayerInWorld();
        var capital = (CapitalBlock) Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_greek_ionic_capital"));
        var hit = new BlockHitResult(Vec3d.ofBottomCenter(anchor), Direction.UP, support, false);
        Direction[] fronts = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
        CapitalOrientation[] turns = {CapitalOrientation.STRAIGHT, CapitalOrientation.STRAIGHT_90,
                CapitalOrientation.STRAIGHT_180, CapitalOrientation.STRAIGHT_270};
        for (CapitalBlock.Size size : CapitalBlock.Size.values()) {
            player.setSneaking(size == CapitalBlock.Size.DOUBLE);
            for (int quarter = 0; quarter < turns.length; quarter++) {
                player.setYaw(fronts[quarter].getOpposite().asRotation());
                player.setStackInHand(Hand.MAIN_HAND, capital.asItem().getDefaultStack());
                var result = capital.asItem().useOnBlock(new ItemUsageContext(player, Hand.MAIN_HAND, hit));
                BlockState placed = world.getBlockState(anchor);
                context.assertTrue(result.isAccepted() && placed.isOf(capital) && placed.get(CapitalBlock.SIZE) == size
                                && capital.orientation(placed) == turns[quarter],
                        "The placed " + size.asString() + " Ionic capital must face the player at yaw " + player.getYaw());
                world.removeBlock(anchor, false);
            }
        }
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void doubleCapitalOccupiesAndReleasesEightCells(TestContext context) {
        var world = context.getWorld();
        Block block = Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_tuscan_capital"));
        BlockPos anchor = context.getAbsolutePos(new BlockPos(2, 2, 2));
        BlockState large = block.getDefaultState().with(CapitalBlock.SIZE, CapitalBlock.Size.DOUBLE);
        world.setBlockState(anchor, large, Block.NOTIFY_ALL);
        for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            BlockPos cell = anchor.add(x, y, z);
            context.assertTrue(x == 0 && y == 0 && z == 0
                    ? world.getBlockState(cell).isOf(block)
                    : world.getBlockState(cell).getBlock() instanceof com.oliver.daedalon.block.CapitalPartBlock,
                    "Double capital must occupy all eight cells");
        }
        world.setBlockState(anchor, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
            context.assertTrue(world.getBlockState(anchor.add(x, y, z)).isAir(), "Removed capital must clear its cells");
        world.setBlockState(anchor, block.getDefaultState(), Block.NOTIFY_ALL);
        BlockPos occupied = anchor.add(1, 0, 0);
        world.setBlockState(occupied, Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);
        world.setBlockState(anchor, large, Block.NOTIFY_ALL);
        context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SIZE) == CapitalBlock.Size.DOUBLE,
                "Direct edits must support Large beside a neighbouring block");
        context.assertTrue(world.getBlockState(occupied).isOf(Blocks.STONE),
                "Resizing must never replace a neighbouring block");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void capitalsAlignToEveryQuadrantOfLargeErydonColumn(TestContext context) {
        var world = context.getWorld();
        BlockPos support = context.getAbsolutePos(new BlockPos(2, 2, 2));
        BlockPos anchor = support.up();
        Block capitalBlock = Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_tuscan_capital"));
        var player = context.createMockCreativeServerPlayerInWorld();
        player.changeGameMode(GameMode.CREATIVE);
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
            world.setBlockState(support.add(x, 0, z), LargeColumnFixture.BLOCK.getDefaultState()
                    .with(LargeColumnFixture.X, x).with(LargeColumnFixture.Z, z)
                    .with(LargeColumnFixture.SECTION, LargeColumnFixture.Section.CAPITAL_UPPER), Block.NOTIFY_ALL);

        for (int clickedX = 0; clickedX < 2; clickedX++) for (int clickedZ = 0; clickedZ < 2; clickedZ++) {
            BlockPos clicked = support.add(clickedX, 0, clickedZ);
            player.setStackInHand(Hand.MAIN_HAND, capitalBlock.asItem().getDefaultStack());
            var hit = new BlockHitResult(new Vec3d(clicked.getX() + 0.5, clicked.getY() + 1, clicked.getZ() + 0.5),
                    Direction.UP, clicked, false);
            capitalBlock.asItem().useOnBlock(new ItemUsageContext(player, Hand.MAIN_HAND, hit));
            BlockState placed = world.getBlockState(anchor);
            context.assertTrue(placed.isOf(capitalBlock) && placed.get(CapitalBlock.SIZE) == CapitalBlock.Size.DOUBLE,
                    "Capital must be double and anchored at the column corner for every clicked quadrant");
            for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                if (x == 0 && y == 0 && z == 0) continue;
                context.assertTrue(world.getBlockState(anchor.add(x, y, z)).getBlock() instanceof CapitalPartBlock,
                        "Aligned double capital must reserve the complete two-by-two footprint");
            }
            world.setBlockState(anchor, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        }
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 400)
    public void squareAndGothicTransitionsCoverEveryCapitalStyleSizeAndFinish(TestContext context) {
        var world = context.getWorld();
        BlockPos anchor = context.getAbsolutePos(new BlockPos(2, 2, 2));
        int checked = 0;
        for (Block block : Registries.BLOCK) {
            if (!(block instanceof CapitalBlock capital)) continue;
            for (CapitalTransition transition : java.util.List.of(CapitalTransition.SQUARE, CapitalTransition.GOTHIC,
                    CapitalTransition.SQUARE_SHAFT, CapitalTransition.GOTHIC_SHAFT)) {
                Block support = transition == CapitalTransition.SQUARE || transition == CapitalTransition.SQUARE_SHAFT
                        ? LargeColumnFixture.SQUARE : LargeColumnFixture.GOTHIC;
                BlockState supportState = support.getDefaultState();
                if (transition == CapitalTransition.SQUARE_SHAFT || transition == CapitalTransition.GOTHIC_SHAFT)
                    supportState = supportState.with(LargeColumnFixture.CAPITAL, LargeColumnFixture.Capital.NONE);
                for (CapitalBlock.Size size : CapitalBlock.Size.values()) {
                    int width = size == CapitalBlock.Size.DOUBLE ? 2 : 1;
                    for (int x = 0; x < width; x++) for (int z = 0; z < width; z++)
                        world.setBlockState(anchor.add(x, -1, z), supportState, Block.NOTIFY_ALL);
                    world.setBlockState(anchor, capital.getDefaultState().with(CapitalBlock.SIZE, size), Block.NOTIFY_ALL);
                    BlockState fitted = world.getBlockState(anchor);
                    context.assertTrue(fitted.get(CapitalBlock.SUPPORT) == transition, "Commands and structure-style placements must fit automatically");
                    var encoded = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, fitted).result().orElseThrow();
                    context.assertTrue(BlockState.CODEC.parse(NbtOps.INSTANCE, encoded).result().orElseThrow() == fitted,
                            "Automatic support must survive save/load and structure copies");
                    context.assertTrue(fitted.rotate(BlockRotation.CLOCKWISE_90).get(CapitalBlock.SUPPORT) == transition,
                            "A tool rotation must preserve the automatic support profile");
                    var shape = capital.shapeForCell(fitted, 0, 0, 0);
                    context.assertTrue(shape == capital.shapeForCell(fitted, 0, 0, 0), "Collar shapes must be cached across lookups");
                    double tolerance = width / 32.0;
                    double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
                    for (int x=0; x<width; x++) for (int z=0; z<width; z++) {
                        var cell = capital.shapeForCell(fitted, x, 0, z);
                        if (!cell.isEmpty()) {
                            lo = Math.min(lo, x + cell.getMin(Direction.Axis.X));
                            hi = Math.max(hi, x + cell.getMax(Direction.Axis.X));
                        }
                    }
                    context.assertTrue(lo <= width * transition.profile(size).minX() + tolerance
                                    && hi >= width * transition.profile(size).maxX() - tolerance,
                            "The occupied cells together must follow the rendered collar footprint");
                    world.setBlockState(anchor, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                    for (int x = 0; x < width; x++) for (int z = 0; z < width; z++)
                        world.setBlockState(anchor.add(x, -1, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                    checked++;
                }
            }
        }
        context.assertTrue(checked == 2592, "Test six capital styles, 54 finishes, two sizes and all head/shaft supports");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void transitionsRefreshWhenAnySupportCellChangesAndStayOffCircularColumns(TestContext context) {
        var world = context.getWorld();
        BlockPos anchor = context.getAbsolutePos(new BlockPos(2, 2, 2));
        var capital = (CapitalBlock) Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_tuscan_capital"));
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
            world.setBlockState(anchor.add(x, -1, z), LargeColumnFixture.SQUARE.getDefaultState(), Block.NOTIFY_ALL);
        world.setBlockState(anchor, capital.getDefaultState().with(CapitalBlock.SIZE, CapitalBlock.Size.DOUBLE), Block.NOTIFY_ALL);
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            BlockPos support = anchor.add(x, -1, z);
            world.setBlockState(support, Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);
            context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == CapitalTransition.NONE,
                    "Changing any of four support cells must remove the double collar");
            world.setBlockState(support, LargeColumnFixture.SQUARE.getDefaultState(), Block.NOTIFY_ALL);
            context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == CapitalTransition.SQUARE,
                    "Restoring the support must restore the collar without a tick or re-placement");
        }
        world.setBlockState(anchor, capital.getDefaultState(), Block.NOTIFY_ALL);
        context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == CapitalTransition.SQUARE,
                "Shrinking must keep the standard square collar");
        world.setBlockState(anchor.down(), LargeColumnFixture.BLOCK.getDefaultState(), Block.NOTIFY_ALL);
        context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == CapitalTransition.NONE,
                "Circular columns must retain their original capital rim");
        world.setBlockState(anchor.down(), LargeColumnFixture.GOTHIC.getDefaultState(), Block.NOTIFY_ALL);
        context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == CapitalTransition.GOTHIC,
                "Existing placements must refit from a local downward neighbour update");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void actualErydonColumnControlsRefitHeadsAndBareShaftsWithoutReplacingTheCapital(TestContext context) {
        if (!hasRealErydon(context)) { context.complete(); return; }
        var world = context.getWorld();
        BlockPos anchor = context.getAbsolutePos(new BlockPos(3, 4, 3));
        var capital = (CapitalBlock) Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_tuscan_capital"));
        var player = new WarningPlayer(world.getServer(), world);
        for (String form : java.util.List.of("square", "gothic")) {
            Block column = Registries.BLOCK.get(net.minecraft.util.Identifier.of("erydon", "aganite_column_" + form));
            context.assertTrue(!column.getDefaultState().isAir(), "The real ERYDON column must be installed");
            world.setBlockState(anchor.down(2), column.getDefaultState(), Block.NOTIFY_ALL);
            world.setBlockState(anchor.down(), column.getDefaultState(), Block.NOTIFY_ALL);
            world.setBlockState(anchor, capital.getDefaultState(), Block.NOTIFY_ALL);
            CapitalTransition head = form.equals("square") ? CapitalTransition.SQUARE : CapitalTransition.GOTHIC;
            CapitalTransition shaft = form.equals("square") ? CapitalTransition.SQUARE_SHAFT : CapitalTransition.GOTHIC_SHAFT;
            context.assertTrue(named(world.getBlockState(anchor.down()), "part").equals("capital"), "Real stack must expose its top capital part");
            context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == head, "Existing native heads must retain the original support value");
            for (int click = 0; click < 3 && !named(world.getBlockState(anchor.down()), "capital").equals("none"); click++) {
                clickColumn(column, world, anchor.down(), player);
            }
            context.assertTrue(named(world.getBlockState(anchor.down()), "capital").equals("none"), "Side clicks must reach the real Capital None option");
            context.assertTrue(world.getBlockState(anchor).isOf(capital)
                            && world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == shaft,
                    "The existing Daedalon capital must refit immediately after the real None control");
            // A stored pillar is bare regardless of its remembered capital choice.
            BlockState pillar = withNamed(world.getBlockState(anchor.down()), "part", "pillar");
            pillar = withNamed(pillar, "capital", "georgian");
            context.assertTrue(com.oliver.daedalon.block.CapitalSupportPlacement.fitted(
                    capital.getDefaultState(), new SingleSupportView(world, anchor.down(), pillar), anchor)
                    .get(CapitalBlock.SUPPORT) == shaft, "A real bare pillar must not be mistaken for its remembered head style");
            clickColumn(column, world, anchor.down(), player);
            context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == head,
                    "Cycling back to the native head must restore the legacy profile without a tick");
            world.setBlockState(anchor, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            world.setBlockState(anchor.down(), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            world.setBlockState(anchor.down(2), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        }
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void fittedIonicFollowsOnlyWholeShaftTurns(TestContext context) {
        if (!hasRealErydon(context)) { context.complete(); return; }
        var capability = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("erydon")
                .orElseThrow().getMetadata().getCustomValue("erydon:whole_column_rotation");
        boolean turns = capability != null && capability.getType() == net.fabricmc.loader.api.metadata.CustomValue.CvType.BOOLEAN
                && capability.getAsBoolean();
        var world = context.getWorld();
        BlockPos anchor = context.getAbsolutePos(new BlockPos(3, 4, 3));
        var capital = (CapitalBlock) Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_greek_ionic_capital"));
        var ready = capital.getDefaultState().with(CapitalBlock.IONIC_ORIENTATION, CapitalOrientation.STRAIGHT_180);
        var player = new WarningPlayer(world.getServer(), world);
        player.sneaking = true;
        for (String form : java.util.List.of("square", "gothic")) {
            Block column = Registries.BLOCK.get(net.minecraft.util.Identifier.of("erydon", "aganite_column_" + form));
            var straight = form.equals("square") ? CapitalTransition.SQUARE_SHAFT : CapitalTransition.GOTHIC_SHAFT;
            var diagonal = form.equals("square") ? CapitalTransition.SQUARE_SHAFT_DIAGONAL : CapitalTransition.GOTHIC_SHAFT_DIAGONAL;
            var shaft = withNamed(column.getDefaultState(), "capital", "none");
            world.setBlockState(anchor.down(2), shaft, Block.NOTIFY_ALL);
            world.setBlockState(anchor.down(), shaft, Block.NOTIFY_ALL);
            var bareTop = world.getBlockState(anchor.down());
            for (String flag : java.util.List.of("capital_orientation", "base_orientation")) {
                var legacy = withNamed(bareTop, flag, "diagonal");
                var fitted = com.oliver.daedalon.block.CapitalSupportPlacement.fitted(ready,
                        new SingleSupportView(world, anchor.down(), legacy), anchor);
                context.assertTrue(fitted.get(CapitalBlock.SUPPORT) == (turns ? diagonal : straight)
                                && capital.orientation(fitted) == (turns ? CapitalOrientation.DIAGONAL_225 : CapitalOrientation.STRAIGHT_180),
                        "A single saved end flag must follow the installed ERYDON shaft behaviour");
            }
            world.setBlockState(anchor, ready, Block.NOTIFY_ALL);
            clickColumn(column, world, anchor.down(), player);
            var turned = world.getBlockState(anchor);
            context.assertTrue(turned.get(CapitalBlock.SUPPORT) == (turns ? diagonal : straight)
                            && capital.orientation(turned) == (turns ? CapitalOrientation.DIAGONAL_225 : CapitalOrientation.STRAIGHT_180),
                    "Shaft and collar must turn together without losing the Ionic quadrant");
            world.removeBlock(anchor, false);
            world.setBlockState(anchor, ready, Block.NOTIFY_ALL);
            context.assertTrue(world.getBlockState(anchor) == turned, "Fitting after the turn must give the same join");
            clickColumn(column, world, anchor.down(), player);
            context.assertTrue(world.getBlockState(anchor) == ready.with(CapitalBlock.SUPPORT, straight),
                    "Turning back must restore the original carving and straight collar");
            world.removeBlock(anchor, false);
            world.removeBlock(anchor.down(), false);
            world.removeBlock(anchor.down(2), false);
        }
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
    public void actualLargeErydonSupportsRequireFourMatchingProfilesNotOnlyTheSameBlock(TestContext context) {
        if (!hasRealErydon(context)) { context.complete(); return; }
        var world = context.getWorld();
        BlockPos anchor = context.getAbsolutePos(new BlockPos(3, 4, 3));
        var capital = (CapitalBlock) Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_tuscan_capital"));
        var player = new WarningPlayer(world.getServer(), world);
        for (String form : java.util.List.of("square", "gothic")) {
            Block column = Registries.BLOCK.get(net.minecraft.util.Identifier.of("erydon", "aganite_column_" + form));
            CapitalTransition head = form.equals("square") ? CapitalTransition.SQUARE : CapitalTransition.GOTHIC;
            CapitalTransition shaft = form.equals("square") ? CapitalTransition.SQUARE_SHAFT : CapitalTransition.GOTHIC_SHAFT;
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                world.setBlockState(anchor.add(x, -2, z), column.getDefaultState(), Block.NOTIFY_ALL);
                world.setBlockState(anchor.add(x, -1, z), column.getDefaultState(), Block.NOTIFY_ALL);
            }
            world.setBlockState(anchor, capital.getDefaultState().with(CapitalBlock.SIZE, CapitalBlock.Size.DOUBLE), Block.NOTIFY_ALL);
            context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT) == head, "Four native heads must retain their existing large collar");
            int changed = 0;
            for (int x = 1; x >= 0; x--) for (int z = 1; z >= 0; z--) {
                BlockPos support = anchor.add(x, -1, z);
                for (int click = 0; click < 3 && !named(world.getBlockState(support), "capital").equals("none"); click++)
                    clickColumn(column, world, support, player);
                changed++;
                context.assertTrue(world.getBlockState(anchor).get(CapitalBlock.SUPPORT)
                                == (changed == 4 ? shaft : CapitalTransition.NONE),
                        "Every helper must refresh profile agreement when a real supporting column changes");
            }
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
                context.assertTrue(world.getBlockState(anchor.add(x, -1, z)).isOf(column), "Mixed-profile rejection must not rely on different block identities");
            world.setBlockState(anchor, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                world.setBlockState(anchor.add(x, -1, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                world.setBlockState(anchor.add(x, -2, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
        context.complete();
    }

    private static void clickColumn(Block column, ServerWorld world, BlockPos pos, WarningPlayer player) {
        world.getBlockState(pos).onUseWithItem(player.getMainHandStack(), world, player, Hand.MAIN_HAND,
                new BlockHitResult(new Vec3d(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ()), Direction.NORTH, pos, false));
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void pilasterTracksStructuralFacing(TestContext context) {
        var world = context.getWorld();
        BlockPos pos = context.getAbsolutePos(new BlockPos(2, 2, 2));
        var block = (CapitalBlock) Registries.BLOCK.get(net.minecraft.util.Identifier.of("daedalon", "aganite_greek_ionic_capital"));
        var standard = block.getDefaultState().with(block.orientationProperty(), CapitalOrientation.DIAGONAL);
        var fit = CapitalBlock.SUPPORT;
        var face = net.minecraft.state.property.Properties.HORIZONTAL_FACING;
        var head = LargeColumnFixture.PILASTER.getDefaultState().with(face, Direction.NORTH);
        var bare = withNamed(head, "capital", "none");
        var north = standard.with(fit, CapitalTransition.PILASTER_NORTH);
        java.util.function.Consumer<BlockState> below = s -> world.setBlockState(pos.down(), s, Block.NOTIFY_ALL);
        java.util.function.Consumer<BlockState> expect = s -> context.assertTrue(world.getBlockState(pos) == s,
                "Expected " + s + ", got " + world.getBlockState(pos));

        below.accept(bare);
        var placer = context.createMockCreativeServerPlayerInWorld();
        placer.setYaw(Direction.EAST.asRotation());
        var placement = new net.minecraft.item.ItemPlacementContext(placer, Hand.MAIN_HAND, block.asItem().getDefaultStack(),
                new BlockHitResult(Vec3d.ofCenter(pos.down()).add(0, .5, 0), Direction.UP, pos.down(), false));
        var fittedPlacement = block.getDefaultState().with(block.orientationProperty(), CapitalOrientation.STRAIGHT_90)
                .with(fit, CapitalTransition.PILASTER_NORTH);
        context.assertTrue(block.getPlacementState(placement) == fittedPlacement,
                "Ordinary placement must fit the pilaster while facing the player");
        world.setBlockState(pos, standard.with(fit, CapitalTransition.PILASTER_WEST), Block.NOTIFY_ALL);
        expect.accept(north);
        context.assertTrue(north.rotate(BlockRotation.CLOCKWISE_90) == standard.rotate(BlockRotation.CLOCKWISE_90)
                .with(fit, CapitalTransition.PILASTER_EAST), "Rotate the stored outward face");
        context.assertTrue(north.mirror(BlockMirror.LEFT_RIGHT) == standard.mirror(BlockMirror.LEFT_RIGHT)
                .with(fit, CapitalTransition.PILASTER_SOUTH), "Mirror the stored outward face");

        for (Direction d : Direction.Type.HORIZONTAL) {
            below.accept(withNamed(head, "part", "pillar").with(face, d)); // remembered native head, bare top
            var support = world.getBlockState(pos).get(fit);
            context.assertTrue(support.isPilaster() && support.pilasterFacing() == d
                    && support.asString().equals("pilaster_" + d.asString()), "Bare pillar facing " + d);
            var box = block.renderedBounds(world.getBlockState(pos));
            boolean flush = switch (d) {
                case NORTH -> box.maxZ == 1;
                case EAST -> box.minX == 0;
                case SOUTH -> box.minZ == 0;
                case WEST -> box.maxX == 1;
                default -> false;
            };
            context.assertTrue(flush && box.minY == 0 && Math.abs(box.maxY-1) < .00003,
                    "Mounted render bounds must stop at the back and retain the top");
            expect.accept(standard.with(fit, support));
        }
        below.accept(head);
        expect.accept(standard);
        below.accept(bare);
        expect.accept(north);
        below.accept(Blocks.AIR.getDefaultState());
        expect.accept(standard);

        below.accept(bare);
        var large = standard.with(CapitalBlock.SIZE, CapitalBlock.Size.DOUBLE);
        world.setBlockState(pos, large, Block.NOTIFY_ALL);
        expect.accept(large); // one pilaster cannot fit a Large capital
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
            world.setBlockState(pos.add(x, -1, z), bare, Block.NOTIFY_ALL);
        expect.accept(large); // Even four identical bare pilasters are not a Large support.
        var corner = pos.add(1, 0, 1);
        var helper = world.getBlockState(corner);
        world.setBlockState(corner.down(), bare.with(face, Direction.WEST), Block.NOTIFY_ALL);
        expect.accept(large);
        context.assertTrue(CapitalPartBlock.isOwnedBy(helper, corner, pos) && world.getBlockState(corner) == helper,
                "Changing a pilaster below a Large capital must preserve its helpers");
        context.complete();
    }

    private static boolean hasRealErydon(TestContext context) {
        boolean loaded = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("erydon");
        context.assertTrue(loaded || !Boolean.getBoolean("daedalon.test.requireErydon"),
                "This integration run requires the real ERYDON companion");
        return loaded;
    }

    private static String named(BlockState state, String propertyName) {
        var property = state.getBlock().getStateManager().getProperty(propertyName);
        Object value = state.getEntries().get(property);
        return value instanceof net.minecraft.util.StringIdentifiable named ? named.asString() : "";
    }

    private static <T extends Comparable<T>> BlockState withNamed(BlockState state, net.minecraft.state.property.Property<T> property, String value) {
        return state.with(property, property.parse(value).orElseThrow());
    }

    private static BlockState withNamed(BlockState state, String property, String value) {
        return withNamed(state, state.getBlock().getStateManager().getProperty(property), value);
    }

    private record SingleSupportView(net.minecraft.world.BlockView delegate, BlockPos position, BlockState state)
            implements net.minecraft.world.BlockView {
        @Override public net.minecraft.block.entity.BlockEntity getBlockEntity(BlockPos pos) { return delegate.getBlockEntity(pos); }
        @Override public BlockState getBlockState(BlockPos pos) { return pos.equals(position) ? state : delegate.getBlockState(pos); }
        @Override public net.minecraft.fluid.FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return delegate.getHeight(); }
        @Override public int getBottomY() { return delegate.getBottomY(); }
    }
}
