package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.*;
import com.oliver.daedalon.glaux.GlauxBlock;
import com.oliver.daedalon.glaux.GlauxRegistry;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.concurrent.atomic.AtomicInteger;

/** Exercises the real world iterator and DDA, including direct editor writes and occupied proxy cells. */
public final class DecorOverhangGameTests {
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE;
    private static final ThreadLocal<AtomicInteger> COLLISION_READS = new ThreadLocal<>();

    /** Simulates a global collision hook which reads the owner block from the supplied world. */
    public static void onCollisionShape(BlockView view, BlockPos pos) {
        AtomicInteger reads = COLLISION_READS.get();
        if (reads != null && view instanceof World world) {
            reads.incrementAndGet();
            world.getBlockState(pos);
        }
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void chunkLoadIndexesBenchWithoutReenteringTheWorld(TestContext context) {
        var world = context.getWorld();
        var base = context.getAbsolutePos(new BlockPos(4, 26, 4));
        var owner = new BlockPos((base.getX() & ~15) + 15, base.getY(), base.getZ());
        var bench = Registries.BLOCK.get(Identifier.of("daedalon", "aganite_hedra")).getDefaultState()
                .with(BenchBlock.FACING, Direction.SOUTH).with(BenchBlock.WIDTH, 4);
        var chunk = world.getWorldChunk(owner);
        world.setBlockState(owner, bench, FLAGS);
        try {
            var cell = owner.east();
            var above = Vec3d.ofCenter(cell).add(0, 2, 0);
            var below = above.add(0, -4, 0);
            var air = Blocks.AIR.getDefaultState();
            FinialRaycast.forgetChunk(world, chunk.getPos().x, chunk.getPos().z);
            context.assertTrue(FinialRaycast.closest(world, above, below, cell, air, null) == null,
                    "The owner must be absent from the index before reloading the chunk");
            var reads = new AtomicInteger();
            COLLISION_READS.set(reads);
            try {
                bench.getCollisionShape(world, owner, ShapeContext.absent());
                context.assertTrue(reads.getAndSet(0) > 0, "The test collision hook must see an ordinary live-world query");
                // This already-published chunk lets a buggy callback return instead of hanging the test server.
                FinialRaycast.loadChunk(world, chunk);
                context.assertTrue(reads.get() == 0, "Chunk indexing let a collision hook request a chunk still being loaded");
            } finally {
                COLLISION_READS.remove();
            }
            var expected = bench.getOutlineShape(world, owner).raycast(above, below, owner);
            var hit = FinialRaycast.closest(world, above, below, cell, air, null);
            context.assertTrue(expected != null && hit != null && hit.getBlockPos().equals(owner)
                            && hit.getPos().squaredDistanceTo(expected.getPos()) < 1e-10,
                    "Chunk load must rebuild the selectable bench surface in the neighbouring chunk");
        } finally {
            world.removeBlock(owner, false);
        }
        context.complete();
    }

    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE,tickLimit=400)
    public void overlappingBenchesOccludeAndTieBySurface(TestContext context) {
        var world=context.getWorld();
        var player=context.createMockCreativeServerPlayerInWorld();
        BlockPos centre=context.getAbsolutePos(new BlockPos(3,14,3));
        var bench=Registries.BLOCK.get(Identifier.of("daedalon","aganite_hedra")).getDefaultState()
                .with(BenchBlock.FACING,Direction.SOUTH).with(BenchBlock.WIDTH,4);
        var west=centre.west();
        var east=centre.east();
        Vec3d below=Vec3d.ofCenter(centre).add(0,-1,0), above=below.add(0,3,0);
        for (boolean reverse:new boolean[]{false,true}) {
            world.setBlockState(reverse?west:east,bench,FLAGS);
            world.setBlockState(reverse?east:west,bench,FLAGS);
            var first=bench.getOutlineShape(world,west).raycast(above,below,west);
            var second=bench.getOutlineShape(world,east).raycast(above,below,east);
            context.assertTrue(first!=null && second!=null && first.getPos().squaredDistanceTo(second.getPos())<1e-10,
                    "Both decorative seats must have a real coincident surface in their shared empty cell");
            var expected=west.asLong()<east.asLong()?west:east;
            context.assertTrue(ray(world,above,below,player).getBlockPos().equals(expected),"Equal decorative surfaces depended on placement order");
            world.setBlockState(centre,Blocks.SNOW.getDefaultState(),FLAGS);
            context.assertTrue(ray(world,above,below,player).getBlockPos().equals(expected),"A lower vanilla surface obscured the seat");
            world.setBlockState(centre,Blocks.STONE.getDefaultState(),FLAGS);
            context.assertTrue(ray(world,above,below,player).getBlockPos().equals(centre),"Nearer solid block must win");
            world.removeBlock(centre,false);
            world.removeBlock(east,false);
            world.removeBlock(west,false);
        }
        context.complete();
    }

    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE,tickLimit=400)
    public void directSectionEditsReindexFarStatueTipsAcrossChunks(TestContext context) {
        var world=context.getWorld();
        var player=context.createMockCreativeServerPlayerInWorld();
        var start=context.getAbsolutePos(new BlockPos(3,18,3));
        BlockPos pos=new BlockPos(((start.getX()>>4)<<4)+15,start.getY(),start.getZ());
        var base=Registries.BLOCK.stream().filter(b -> b instanceof StatueBlock).findFirst().orElseThrow().getDefaultState();
        var section=world.getWorldChunk(pos).getSection(world.getSectionIndex(pos.getY()));
        int travelled=0;
        for(var facing:Direction.Type.HORIZONTAL) for(boolean offset:new boolean[]{false,true})
            for(var size:StatueBlock.StatueSize.values()) {
                var state=base.with(StatueBlock.SIZE,size).with(StatueBlock.FACING,facing).with(StatueBlock.OFFSET,offset);
                section.setBlockState(pos.getX()&15,pos.getY()&15,pos.getZ()&15,state);
                var shape=state.getCollisionShape(world,pos);
                Vec3d sample=shape.getBoundingBoxes().stream().map(Box::getCenter)
                        .max(java.util.Comparator.comparingDouble(p -> p.y)).orElseThrow();
                if (sample.y<2) continue;
                var inside=Vec3d.of(pos).add(sample);
                var query=Box.of(inside,.002,.002,.002);
                context.assertFalse(world.isSpaceEmpty(null,query),"Remote statue tip did not stop motion "+state);
                var stand=new net.minecraft.entity.decoration.ArmorStandEntity(world,inside.x,
                        pos.getY()+shape.getMax(Direction.Axis.Y)+.3,inside.z);
                double drop=-1.5;
                double expectedDrop=shape.offset(pos.getX(),pos.getY(),pos.getZ()).calculateMaxDistance(
                        Direction.Axis.Y,stand.getBoundingBox(),drop);
                double before=stand.getY();
                stand.move(net.minecraft.entity.MovementType.SELF,new Vec3d(0,drop,0));
                context.assertTrue(expectedDrop>drop+.01 && Math.abs(stand.getY()-before-expectedDrop)<1e-6,
                        "Entity movement did not stop at the distant statue geometry "+state);
                stand.discard();
                var a=inside.add(3,0,0);
                var b=inside.add(-3,0,0);
                var expected=state.getOutlineShape(world,pos).raycast(a,b,pos);
                var chosen=ray(world,a,b,player);
                context.assertTrue(expected!=null && chosen.getBlockPos().equals(pos)
                        && chosen.getPos().squaredDistanceTo(expected.getPos())<1e-9,"Ray missed remote statue surface "+state);
                section.setBlockState(pos.getX()&15,pos.getY()&15,pos.getZ()&15,Blocks.AIR.getDefaultState());
                context.assertTrue(world.isSpaceEmpty(null,query),"Editor removal left a phantom collision");
                context.assertTrue(ray(world,a,b,player).getType()==HitResult.Type.MISS,"Editor removal left a phantom target");
                travelled++;
            }
        section.setBlockState(pos.getX()&15,pos.getY()&15,pos.getZ()&15,Blocks.AIR.getDefaultState());
        context.assertTrue(travelled>=8,"The direct-write fixture did not exercise every facing and offset");
        context.complete();
    }

    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE)
    public void occupiedBasinRimKeepsVisibleSurfaceAndHighlight(TestContext context) {
        var world=context.getWorld();
        var player=context.createMockCreativeServerPlayerInWorld();
        var base=context.getAbsolutePos(new BlockPos(4,16,4));
        var owner=new BlockPos(((base.getX()>>4)<<4)+15,base.getY(),base.getZ());
        var state=Registries.BLOCK.get(Identifier.of("daedalon","aganite_louterion_basin")).getDefaultState()
                .with(LouterionBasinBlock.SIZE,TwoSizeDecorBlock.Size.LARGE);
        var cell=owner.east().up();
        world.setBlockState(cell,Blocks.OAK_SLAB.getDefaultState(),FLAGS);
        world.setBlockState(owner,state,FLAGS);
        var local=DecorAssemblyShapes.part(world,owner,state,1,1,0,true);
        var largest=local.getBoundingBoxes().stream().max(java.util.Comparator.comparingDouble(
                box -> (box.maxX-box.minX)*(box.maxY-box.minY)*(box.maxZ-box.minZ))).orElseThrow();
        Vec3d inner=Vec3d.of(cell).add(largest.getCenter());
        var top=inner.add(0,2,0);
        var bottom=inner.add(0,-.05,0);
        var physical=local.raycast(top,bottom,cell);
        var selected=ray(world,top,bottom,player);
        context.assertTrue(physical!=null && selected instanceof DecorOverhangs.PartHit && selected.getBlockPos().equals(owner)
                && physical.getPos().squaredDistanceTo(selected.getPos())<1e-9,"Foreign cell broke the visible rim");
        var outline=((DecorOverhangs.PartHit)selected).outline(world).raycast(top,bottom,owner);
        context.assertTrue(outline!=null && outline.getPos().squaredDistanceTo(physical.getPos())<1e-9,"Highlight stayed at the clipped controller");
        context.assertFalse(world.isSpaceEmpty(null,Box.of(inner,.001,.001,.001)),"Rim lost collision over the foreign cell");
        // A player can reach the visible rim even when the registered centre is outside vanilla's distance.
        double reach=player.getBlockInteractionRange()+1.0;
        var eyes=selected.getPos().add(0,reach-.2,0);
        world.getServer().getPlayerManager().getOpList().add(new net.minecraft.server.OperatorEntry(player.getGameProfile(),4,false));
        player.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
        player.networkHandler.onTeleportConfirm(new net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket(1));
        player.refreshPositionAndAngles(eyes.x,eyes.y-player.getStandingEyeHeight(),eyes.z,0,90);
        context.assertTrue(player.getEyePos().squaredDistanceTo(eyes)<1e-6,"Mock player's eye must be over the tested rim");
        context.assertFalse(player.canInteractWithBlockAt(owner,1.0),"Must exercise extended server reach beyond the vanilla block box");
        var missing=owner.west().up();
        var section=world.getWorldChunk(missing).getSection(world.getSectionIndex(missing.getY()));
        section.setBlockState(missing.getX()&15,missing.getY()&15,missing.getZ()&15,Blocks.AIR.getDefaultState());
        // Empty-hand use now cycles the basin size. A bucket leaves that control alone,
        // so this packet exercises the large basin's own helper repair on the visible rim.
        player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,net.minecraft.item.Items.BUCKET.getDefaultStack());
        player.networkHandler.onPlayerInteractBlock(new net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket(
                net.minecraft.util.Hand.MAIN_HAND,selected,1));
        context.assertTrue(world.getBlockState(missing).getBlock() instanceof FountainBasinPartBlock,
                "Server rejected the remote rim click before the basin could restore its missing helper");
        // Buckets send the ordinary item-use action and perform a shorter fresh ray from the player's eye.
        var near=selected.getPos().add(0,3.5,0);
        player.refreshPositionAndAngles(near.x,near.y-player.getStandingEyeHeight(),near.z,0,90);
        player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,net.minecraft.item.Items.WATER_BUCKET.getDefaultStack());
        net.minecraft.item.Items.WATER_BUCKET.use(world,player,net.minecraft.util.Hand.MAIN_HAND);
        context.assertTrue(world.getBlockState(owner).get(LouterionBasinBlock.WATERLOGGED),"A real bucket use on the visible rim failed");
        player.refreshPositionAndAngles(eyes.x,eyes.y-player.getStandingEyeHeight(),eyes.z,0,90);
        world.setBlockState(cell,Blocks.STONE.getDefaultState(),FLAGS);
        context.assertTrue(ray(world,top,bottom,player).getBlockPos().equals(cell),"Nearer opaque block lost to the hidden bowl");
        world.setBlockState(cell,Blocks.OAK_SLAB.getDefaultState(),FLAGS);
        player.interactionManager.processBlockBreakingAction(owner,
                net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action.START_DESTROY_BLOCK,Direction.UP,world.getTopY(),2);
        context.assertTrue(world.getBlockState(owner).isAir(),"A real mining action at the remote rim was rejected");
        context.assertTrue(world.getBlockState(cell).isOf(Blocks.OAK_SLAB),"Removing the basin removed the foreign block");
        world.removeBlock(cell,false);
        context.complete();
    }

    private static BlockHitResult ray(ServerWorld world,Vec3d from,Vec3d to,Entity player) {
        return world.raycast(new RaycastContext(from,to,RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,player));
    }

    @GameTest(templateName=FabricGameTest.EMPTY_STRUCTURE)
    public void glauxHeadRemainsVisibleAboveForeignSlabAndKeepsItsNormalUpperTarget(TestContext context) {
        var world=context.getWorld();
        var player=context.createMockCreativeServerPlayerInWorld();
        var owner=context.getAbsolutePos(new BlockPos(3,19,3));
        var head=owner.up();
        world.setBlockState(owner.down(),Blocks.STONE.getDefaultState(),FLAGS);
        for (var facing:Direction.Type.HORIZONTAL) {
            var lower=GlauxRegistry.BLOCK.getDefaultState().with(GlauxBlock.FACING,facing);
            var upper=lower.with(GlauxBlock.HALF,net.minecraft.block.enums.DoubleBlockHalf.UPPER);
            world.setBlockState(head,Blocks.OAK_SLAB.getDefaultState(),FLAGS);
            world.setBlockState(owner,lower,FLAGS);
            context.assertTrue(world.getBlockState(head).isOf(Blocks.OAK_SLAB),"Glaux placement replaced the foreign slab");
            var model=upper.getOutlineShape(world,head);
            var box=model.getBoundingBoxes().stream().max(java.util.Comparator.comparingDouble(p->p.maxY)).orElseThrow();
            var feather=Vec3d.of(head).add(box.getCenter().x,(box.maxY+Math.max(box.minY,.5))*.5,box.getCenter().z);
            var above=feather.add(0,2,0);
            var actual=model.raycast(above,feather,head);
            var hit=ray(world,above,feather,player);
            context.assertTrue(actual!=null && hit instanceof DecorOverhangs.PartHit && hit.getBlockPos().equals(owner)
                    && hit.getPos().squaredDistanceTo(actual.getPos())<1e-10,"A visible Glaux head over a slab must select the lower owner: "+facing);
            var highlight=((DecorOverhangs.PartHit)hit).outline(world).raycast(above,feather,owner);
            context.assertTrue(highlight!=null && highlight.getPos().squaredDistanceTo(actual.getPos())<1e-10,
                    "Glaux outline did not follow the visible upper mesh");
            context.assertFalse(world.isSpaceEmpty(null,Box.of(feather,.0001,.0001,.0001)),"Motion passed through the virtual head");
            world.setBlockState(head,upper,FLAGS);
            var nativeHit=ray(world,above,feather,player);
            context.assertTrue(nativeHit.getBlockPos().equals(head) && !(nativeHit instanceof DecorOverhangs.PartHit)
                    && nativeHit.getPos().squaredDistanceTo(actual.getPos())<1e-10,"An ordinary Glaux upper half must retain its own target");
            world.removeBlock(owner,false);
            world.removeBlock(head,false);
        }
        context.complete();
    }
}
