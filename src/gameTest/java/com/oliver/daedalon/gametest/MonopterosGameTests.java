package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.MonopterosBlock;
import com.oliver.daedalon.block.MonopterosPartBlock;
import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.item.DaedalonDebugProperties;
import com.oliver.daedalon.registry.DecorMaterial;
import com.oliver.daedalon.registry.ModBlocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.OperatorEntry;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class MonopterosGameTests {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, batchId = "monopteros_lighting", tickLimit = 160)
    public void roofBlocksLanternLightAndTheOpenUndersideStaysLit(TestContext context) {
        var world = context.getWorld();
        var dome = Registries.BLOCK.get(new Identifier("daedalon", "aganite_monopteros_dome"));
        var lantern = Registries.BLOCK.get(new Identifier("daedalon", "aganite_georgian_lantern"))
                .getDefaultState().with(LanternBlock.SIZE, LanternBlock.Size.SMALL);
        var fixtures = new ArrayList<DomeLightFixture>();
        BlockPos start = context.getAbsolutePos(new BlockPos(104, 40, 104));
        for (var size : MonopterosBlock.Diameter.values()) {
            var fixture = new DomeLightFixture(start.east(32 * size.ordinal()), size);
            fixtures.add(fixture);
            world.removeBlock(fixture.anchor(), false);
            world.removeBlock(fixture.outsideLamp(), false);
            world.setBlockState(fixture.insideLamp(), lantern, Block.NOTIFY_ALL);
        }

        context.runAtTick(20, () -> {
            for (var fixture : fixtures) {
                checkLight(context, fixture.insideLamp(), 15, "Interior lantern lights the fixture", fixture);
                checkLight(context, fixture.crown(), fixture.openCrownLight(), "Uncovered crown gets direct block light", fixture);
                checkLight(context, fixture.opening(), 13, "Open underside receives the lantern", fixture);
                world.setBlockState(fixture.anchor(),
                        dome.getDefaultState().with(MonopterosBlock.DIAMETER, fixture.size()), Block.NOTIFY_ALL);
            }
        });
        context.runAtTick(45, () -> {
            for (var fixture : fixtures) {
                int crown = world.getLightLevel(LightType.BLOCK, fixture.crown());
                context.assertTrue(crown <= fixture.openCrownLight() - 5,
                        fixture.size() + "m roof should stop direct light through the stone, crown light was " + crown);
                checkLight(context, fixture.opening(), 13, "Light still reaches the underside through the opening", fixture);
                checkLight(context, fixture.insideLamp().up(), 14, "The lantern lights the cavity", fixture);
                System.out.printf("Monopteros %sm block light at crown: %d uncovered, %d with roof; opening: 13%n",
                        fixture.size(), fixture.openCrownLight(), crown);
                world.removeBlock(fixture.insideLamp(), false);
                world.setBlockState(fixture.outsideLamp(), Blocks.GLOWSTONE.getDefaultState(), Block.NOTIFY_ALL);
            }
        });
        context.runAtTick(70, () -> {
            for (var fixture : fixtures) {
                checkLight(context, fixture.crown(), 13, "An exterior lamp can still light the crown", fixture);
                world.removeBlock(fixture.outsideLamp(), false);
                world.removeBlock(fixture.anchor(), false);
                world.setBlockState(fixture.insideLamp(), lantern, Block.NOTIFY_ALL);
            }
        });
        context.runAtTick(95, () -> {
            for (var fixture : fixtures) {
                checkLight(context, fixture.crown(), fixture.openCrownLight(), "Removing the dome clears the old light barrier", fixture);
                world.removeBlock(fixture.insideLamp(), false);
            }
            context.complete();
        });
    }

    private static void checkLight(TestContext context, BlockPos pos, int expected, String stage, DomeLightFixture fixture) {
        int actual = context.getWorld().getLightLevel(LightType.BLOCK, pos);
        context.assertTrue(actual == expected, fixture.size() + "m: " + stage + " (expected " + expected + ", got " + actual + ")");
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, batchId = "monopteros_lighting", tickLimit = 160)
    public void savedRoofPartsUpgradeAndResizeWithoutLeavingOldLight(TestContext context) {
        var world = context.getWorld();
        var dome = Registries.BLOCK.get(new Identifier("daedalon", "aganite_monopteros_dome"));
        BlockPos nearby = context.getAbsolutePos(new BlockPos(176, 40, 220));
        BlockPos anchor = new BlockPos(nearby.getX() | 15, nearby.getY(), nearby.getZ());
        var fixture = new DomeLightFixture(anchor, MonopterosBlock.Diameter.SIX);
        world.removeBlock(anchor, false);
        world.setBlockState(anchor, dome.getDefaultState(), Block.NOTIFY_ALL);
        var chunks = new HashSet<ChunkPos>();
        for (BlockPos part : parts(world, anchor)) {
            chunks.add(new ChunkPos(part));
            world.setBlockState(part, world.getBlockState(part).with(MonopterosPartBlock.LIGHT_PROFILE, 0),
                    Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
        context.assertTrue(chunks.size() >= 2, "The legacy roof must span a chunk edge");
        world.setBlockState(fixture.insideLamp(), Blocks.GLOWSTONE.getDefaultState(), Block.NOTIFY_ALL);
        context.runAtTick(20, () -> {
            checkLight(context, fixture.crown(), fixture.openCrownLight(), "Legacy parts initially pass direct light", fixture);
            for (ChunkPos chunk : chunks) {
                var pos = new BlockPos(chunk.getStartX(), anchor.getY(), chunk.getStartZ());
                ServerChunkEvents.CHUNK_LOAD.invoker().onChunkLoad(world, world.getWorldChunk(pos));
            }
        });
        context.runAtTick(45, () -> {
            context.assertTrue(parts(world, anchor).stream().allMatch(
                    pos -> world.getBlockState(pos).get(MonopterosPartBlock.LIGHT_PROFILE) == 2),
                    "Saved helpers on both sides of the chunk edge should adopt the owner's 6m profile");
            context.assertTrue(world.getLightLevel(LightType.BLOCK, fixture.crown()) <= 7,
                    "Upgrading an already lit roof should remove old light above the crown");
            world.setBlockState(anchor, dome.getDefaultState()
                    .with(MonopterosBlock.DIAMETER, MonopterosBlock.Diameter.EIGHT), Block.NOTIFY_ALL);
        });
        context.runAtTick(70, () -> {
            context.assertTrue(parts(world, anchor).stream().allMatch(
                    pos -> world.getBlockState(pos).get(MonopterosPartBlock.LIGHT_PROFILE) == 3),
                    "Resizing should refresh existing helpers as well as create new ones");
            context.assertTrue(world.getLightLevel(LightType.BLOCK, anchor.up(5)) <= 6,
                    "The enlarged roof should block direct light through its new crown");
            checkLight(context, fixture.opening(), 13, "The larger roof keeps the opening lit", fixture);
            world.removeBlock(fixture.insideLamp(), false);
            world.removeBlock(anchor, false);
            context.complete();
        });
    }

    private record DomeLightFixture(BlockPos anchor, MonopterosBlock.Diameter size) {
        BlockPos insideLamp() { return anchor.up(); }
        BlockPos opening() { return anchor.down(); }
        BlockPos crown() { return anchor.up(size.height); }
        BlockPos outsideLamp() { return crown().up(2); }
        int openCrownLight() { return 16 - size.height; }
    }

    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE)
    public void domesDoNotEmitBreakParticles(TestContext context) {
        for (BlockState part : ModBlocks.monopterosPart().getStateManager().getStates()) {
            context.assertTrue(!part.hasBlockBreakParticles(), "Invisible cells must not emit Aganite fallback particles");
        }
        int owners = 0;
        for (Block block : Registries.BLOCK) {
            if (!(block instanceof MonopterosBlock)) continue;
            owners++;
            for (BlockState state : block.getStateManager().getStates()) {
                context.assertTrue(!state.hasBlockBreakParticles(), "Every dome material and diameter must suppress breaking debris");
            }
        }
        context.assertTrue(owners == 55, "Check all stone, aged stone and bronze domes");
        context.complete();
    }
    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE,tickLimit=400)
    public void ownerlessPartDoesNotBlockNewDomeShell(TestContext context) {
        var world=context.getWorld();
        BlockPos anchor=context.getAbsolutePos(new BlockPos(140,10,140));
        BlockPos staleCell=anchor.add(0,1,3);
        Block dome=Registries.BLOCK.get(new Identifier("daedalon","glacium_aged_monopteros_dome"));
        BlockState domeState=dome.getDefaultState().with(MonopterosBlock.DIAMETER,MonopterosBlock.Diameter.SIX);

        // The distant fixture is outside the structure reset. A previous failed run can leave the owner here.
        world.removeBlock(anchor, false);
        // This saved part points to a missing older owner one block lower and south.
        world.setBlockState(staleCell,ModBlocks.monopterosPart().stateForOffset(new BlockPos(0,2,2)),Block.NOTIFY_ALL);
        context.assertTrue(MonopterosPartBlock.resolveAnchorPos(world,staleCell,world.getBlockState(staleCell))==null,
                "Fixture must be an ownerless saved interaction cell");
        context.assertTrue(MonopterosBlock.canOccupy(world,anchor,domeState),
                "An ownerless interaction cell must not block a replacement dome");

        context.assertTrue(world.setBlockState(anchor,domeState,Block.NOTIFY_ALL),
                "The new dome must actually be placed to repair an ownerless interaction cell");
        BlockState repaired=world.getBlockState(staleCell);
        context.assertTrue(anchor.equals(MonopterosPartBlock.resolveAnchorPos(world,staleCell,repaired)),
                "Placement must replace the stale cell with the new dome's interaction shell");
        var actual = new java.util.HashSet<>(parts(world, anchor));
        var required = new java.util.HashSet<BlockPos>();
        for (var offset : BlockPos.iterate(-4, 0, -4, 4, 5, 4)) {
            if (!offset.equals(BlockPos.ORIGIN) && !com.oliver.daedalon.block.DecorAssemblyShapes.part(
                    world, anchor, domeState, offset.getX(), offset.getY(), offset.getZ(), true).isEmpty()) {
                required.add(anchor.add(offset));
            }
        }
        context.assertTrue(actual.equals(required), "The 6m dome must create each occupied interaction cell");
        world.removeBlock(anchor,false);
        context.assertTrue(parts(world,anchor).isEmpty(),"Removal must clear the repaired interaction shell");
        context.complete();
    }
    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE,tickLimit=400)
    public void flushCrownsAcceptBlocksAndEveryBronzeFinial(TestContext context) {
        var world=context.getWorld();
        BlockPos anchor=context.getAbsolutePos(new BlockPos(110,10,110));
        var player=context.createMockCreativeServerPlayerInWorld();
        player.setPosition(Vec3d.ofCenter(anchor.add(12,8,12)));
        Block dome=Registries.BLOCK.get(new Identifier("daedalon","bronze_monopteros_dome"));
        String[] crowns={"minecraft:stone","daedalon:bronze_balanos_finial","daedalon:bronze_kynara_finial",
                "daedalon:bronze_phlox_finial","daedalon:bronze_sphaira_finial","daedalon:bronze_strobilos_finial"};
        for (var size:MonopterosBlock.Diameter.values()) {
            world.setBlockState(anchor,dome.getDefaultState().with(MonopterosBlock.DIAMETER,size),Block.NOTIFY_ALL);
            BlockPos target=anchor.up(size.height);
            Vec3d crown=Vec3d.of(target).add(.5,0,.5);
            for (String id:crowns) for (String finialSize:new String[]{"small","large"}) {
                // Emulate an existing save's now-empty built-in ornament cell.
                world.setBlockState(target,ModBlocks.monopterosPart().stateForOffset(new BlockPos(0,size.height,0)),Block.NOTIFY_ALL);
                BlockHitResult hit=world.raycast(new RaycastContext(crown.add(0,3,0),crown.add(0,-1,0),
                        RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,player));
                context.assertTrue(hit.getSide()==Direction.UP && hit.getBlockPos().equals(target.down()),"Crown ray must hit the highest occupied block's top: "+size);
                context.assertTrue(Math.abs(hit.getPos().y-crown.y)<1e-6,"Crown shape must end exactly at the integer mesh height");
                Block block=Registries.BLOCK.get(new Identifier(id));
                context.assertTrue(block!=Blocks.AIR,"Missing crown block: "+id);
                ItemStack stack=block.asItem().getDefaultStack();
                stack.getOrCreateSubNbt("BlockStateTag").putString("size",finialSize);
                player.setStackInHand(Hand.MAIN_HAND,stack);
                var result=stack.useOnBlock(new ItemUsageContext(player,Hand.MAIN_HAND,hit));
                context.assertTrue(result.isAccepted() && world.getBlockState(target).isOf(block),"Normal placement must replace the old ornament cell with "+id);
                context.assertTrue(world.getBlockState(anchor).isOf(dome),"Placing a crown must preserve its roof");
                world.removeBlock(target,false);
            }
            // The old tallest 8m ornament occupied Y=5; edits/removal clean it too.
            BlockPos legacy=anchor.up(5);
            world.setBlockState(legacy,ModBlocks.monopterosPart().stateForOffset(new BlockPos(0,5,0)),Block.NOTIFY_ALL);
            world.removeBlock(anchor,false);
            context.assertTrue(parts(world,anchor).isEmpty(),"Removal must clear legacy ornament cells");
        }
        context.complete();
    }
    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE,tickLimit=400)
    public void diametersHollowInteriorRemoteRimAndDebugStick(TestContext context) {
        var world=context.getWorld();
        BlockPos anchor=context.getAbsolutePos(new BlockPos(80,10,80));
        var player=context.createMockCreativeServerPlayerInWorld();
        world.getServer().getPlayerManager().getOpList().add(new OperatorEntry(player.getGameProfile(),4,false));
        player.changeGameMode(GameMode.CREATIVE);
        ItemStack stick=Items.DEBUG_STICK.getDefaultStack();
        player.setStackInHand(Hand.MAIN_HAND,stick);
        for (DecorMaterial material:DecorMaterial.values()) for (boolean aged:new boolean[]{false,true}) {
            Block b=Registries.BLOCK.get(new Identifier("daedalon",material.id()+(aged?"_aged":"")+"_monopteros_dome"));
            context.assertTrue(b instanceof MonopterosBlock,"Missing stone dome");
            context.assertTrue(b.getStateManager().getStates().size()==3,"Only three diameter states are needed");
        }
        Block block=Registries.BLOCK.get(new Identifier("daedalon","bronze_monopteros_dome"));
        context.assertTrue(block instanceof MonopterosBlock,"Missing bronze dome");
        context.assertTrue(block.getDefaultState().get(MonopterosBlock.DIAMETER)==MonopterosBlock.Diameter.SIX,"Default diameter must be 6m");
        for (var size:MonopterosBlock.Diameter.values()) {
            world.setBlockState(anchor,block.getDefaultState().with(MonopterosBlock.DIAMETER,size),Block.NOTIFY_ALL);
            List<BlockPos> parts=parts(world,anchor);
            context.assertTrue(!parts.isEmpty(),"The remote rim needs interaction cells");
            context.assertTrue(world.getBlockEntity(anchor)==null,"No dome block entity");
            for (BlockPos pos:parts) context.assertTrue(world.getBlockEntity(pos)==null,"No part block entity");
            context.assertTrue(world.getBlockState(anchor.up()).isAir(),"The inside must stay hollow");
            Vec3d start=Vec3d.of(anchor).add(.5,.125,size.metres/2.0+2);
            Vec3d end=Vec3d.of(anchor).add(.5,.125,.5);
            BlockHitResult hit=world.raycast(new RaycastContext(start,end,RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,player));
            context.assertTrue(world.getBlockState(hit.getBlockPos()).getBlock() instanceof MonopterosPartBlock,"Vanilla ray must select the outer rim");
            context.assertTrue(MonopterosPartBlock.resolveAnchorPos(world,hit.getBlockPos(),world.getBlockState(hit.getBlockPos())).equals(anchor),"Remote rim must resolve the dome");
            var collision=world.getBlockState(hit.getBlockPos()).getCollisionShape(world,hit.getBlockPos());
            context.assertTrue(!collision.isEmpty(),"Outer rim collision must be present");
            BlockState selected=world.getBlockState(hit.getBlockPos());
            context.assertTrue(selected.getBlock().getPickStack(world,hit.getBlockPos(),selected).isOf(block.asItem()),"Pick block must return the bronze dome");
            world.removeBlock(anchor,false);
            context.assertTrue(parts(world,anchor).isEmpty(),"Removal must clear every owned cell");
        }
        world.setBlockState(anchor,block.getDefaultState(),Block.NOTIFY_ALL);
        for (int i=0;i<9;i++) {
            BlockPos part=parts(world,anchor).get(0);
            BlockHitResult hit=new BlockHitResult(Vec3d.ofCenter(part),Direction.UP,part,false);
            stick.useOnBlock(new ItemUsageContext(player,Hand.MAIN_HAND,hit));
            var expected=new MonopterosBlock.Diameter[]{MonopterosBlock.Diameter.EIGHT,MonopterosBlock.Diameter.FOUR,MonopterosBlock.Diameter.SIX}[i%3];
            context.assertTrue(world.getBlockState(anchor).get(MonopterosBlock.DIAMETER)==expected,"Debug stick must cycle 4/6/8 from the remote rim");
        }
        // The 8m rim may intersect a neighbouring build.
        BlockPos obstacle=anchor.add(4,1,0);
        world.setBlockState(obstacle,Blocks.STONE.getDefaultState(),Block.NOTIFY_ALL);
        context.assertTrue(MonopterosBlock.canOccupy(world,anchor,block.getDefaultState().with(MonopterosBlock.DIAMETER,MonopterosBlock.Diameter.EIGHT)),"Expansion must not overwrite a neighbouring build");
        BlockPos part=parts(world,anchor).get(0);
        stick.useOnBlock(new ItemUsageContext(player,Hand.MAIN_HAND,new BlockHitResult(Vec3d.ofCenter(part),Direction.UP,part,false)));
        context.assertTrue(world.getBlockState(anchor).get(MonopterosBlock.DIAMETER)==MonopterosBlock.Diameter.EIGHT,"The diameter edit must grow around the occupied rim");
        context.assertTrue(world.getBlockState(obstacle).isOf(Blocks.STONE),"Obstacle must remain intact");
        world.removeBlock(obstacle,false);
        part=parts(world,anchor).get(0);
        var partState=world.getBlockState(part);
        partState.getBlock().onBreak(world,part,partState,player);
        world.removeBlock(part,false);
        context.assertTrue(world.getBlockState(anchor).isAir() && parts(world,anchor).isEmpty(),"Breaking any rim cell must remove one complete dome");
        context.complete();
    }
    private static List<BlockPos> parts(net.minecraft.world.World world,BlockPos anchor) {
        List<BlockPos> parts=new ArrayList<>();
        for (int y=0;y<6;y++) for (int x=-4;x<=4;x++) for (int z=-4;z<=4;z++) {
            BlockPos pos=anchor.add(x,y,z);
            if (MonopterosPartBlock.isOwnedBy(world.getBlockState(pos),pos,anchor)) parts.add(pos);
        }
        return parts;
    }
}
