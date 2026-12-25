package com.oliver.daedalon.block;

import com.oliver.daedalon.glaux.GlauxBlock;
import com.oliver.daedalon.mixin.DecorRaycastContext;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/** Shares the sparse overhang lookup between Minecraft's ordered voxel ray and entity broadphase. */
public final class DecorOverhangs {
    public static final ThreadLocal<RaycastContext> CURRENT_RAY = new ThreadLocal<>();
    private static final double EPSILON=1e-7;
    private DecorOverhangs() {}

    public static boolean candidate(BlockState state) {
        var b=state.getBlock();
        return b instanceof BenchBlock || b instanceof TwoSizeDecorBlock || b instanceof StatueBlock
                || b instanceof PlinthBlock || b instanceof UrnBlock || b instanceof PanelBlock || b instanceof CorbelBlock
                || b instanceof FixedDecorBlock || b instanceof FacingDecorBlock || b instanceof FriezeBlock
                || b instanceof GlauxBlock || b instanceof LanternChainBlock || DecorAssemblyShapes.isAssembly(state);
    }

    // Chunk-load callbacks run before the chunk is available to world lookups.
    // Index the decoration's own geometry in local coordinates, including both shapes.
    static Box bounds(BlockState state) {
        Box box;
        var block = state.getBlock();
        if (DecorAssemblyShapes.isAssembly(state)) box=DecorAssemblyShapes.bounds(EmptyBlockView.INSTANCE, BlockPos.ORIGIN, state);
        else if (block instanceof FriezeBlock) box=new Box(-EPSILON,0,-EPSILON,1+EPSILON,1,1+EPSILON);
        else {
            var outline = block.getOutlineShape(state, EmptyBlockView.INSTANCE, BlockPos.ORIGIN, ShapeContext.absent());
            var collision = block.getCollisionShape(state, EmptyBlockView.INSTANCE, BlockPos.ORIGIN, ShapeContext.absent());
            if (outline.isEmpty() && collision.isEmpty()) return null;
            box=outline.isEmpty() ? collision.getBoundingBox() : outline.getBoundingBox();
            if (outline!=collision && !collision.isEmpty()) box=box.union(collision.getBoundingBox());
        }
        return box!=null && (box.minX<0 || box.minY<0 || box.minZ<0 || box.maxX>1 || box.maxY>1 || box.maxZ>1) ? box : null;
    }

    static boolean contains(BlockPos cell,Vec3d p) {
        return p.x>=cell.getX()-EPSILON && p.x<=cell.getX()+1+EPSILON
                && p.y>=cell.getY()-EPSILON && p.y<=cell.getY()+1+EPSILON
                && p.z>=cell.getZ()-EPSILON && p.z<=cell.getZ()+1+EPSILON;
    }

    public static BlockHitResult closest(BlockView world,Vec3d start,Vec3d end,BlockPos cell,
                                         BlockState current,BlockHitResult vanilla,RaycastContext context) {
        if (!(world instanceof FinialRaycast.IndexedWorld))
            return LanternRaycast.closest(world,start,end,cell,current,vanilla);
        var type=context==null ? null : ((DecorRaycastContext)context).daedalon$type();
        if (type!=null && type!=RaycastContext.ShapeType.OUTLINE && type!=RaycastContext.ShapeType.COLLIDER) return vanilla;
        // A hit in a future DDA cell must wait until any intervening opaque block or fluid has been tested.
        BlockHitResult best=vanilla;
        if (context!=null && best!=null && !contains(cell,best.getPos()) && (candidate(current) || current.getBlock() instanceof LanternPartBlock))
            best=null;
        return closestOwner(world,start,end,cell,current,best,context,FinialRaycast.owners(world,cell.asLong()),type);
    }

    static BlockHitResult closestOwner(BlockView world, Vec3d start, Vec3d end, BlockPos cell,
                                       BlockState current, BlockHitResult best, RaycastContext context,
                                       long[] owners, RaycastContext.ShapeType traversal) {
        for (long key:owners) {
            var owner=BlockPos.fromLong(key);
            var state=world.getBlockState(owner);
            if (!candidate(state)) continue;
            boolean assembly=DecorAssemblyShapes.isAssembly(state);
            if (assembly && DecorAssemblyShapes.isOwnedHelper(current,cell,owner,state)) continue;
            VoxelShape shape;
            BlockPos origin;
            if (assembly) {
                origin=cell;
                shape=DecorAssemblyShapes.part(world,owner,state,cell.getX()-owner.getX(),cell.getY()-owner.getY(),
                        cell.getZ()-owner.getZ(),traversal!=RaycastContext.ShapeType.COLLIDER);
            } else {
                origin=owner;
                shape=context==null ? state.getOutlineShape(world,owner) : context.getBlockShape(state,world,owner);
            }
            if (shape.isEmpty()) continue;
            var hit=shape.raycast(start,end,origin);
            // Direct shape queries have no traversal. Ordered rays must hit the current cell.
            if (hit==null || traversal!=null && !contains(cell,hit.getPos())) continue;
            // Exact ties retain the actual resident block. Remaining owners are sorted by their stable coordinates.
            if (best!=null && hit.getPos().squaredDistanceTo(start)>=best.getPos().squaredDistanceTo(start)) continue;
            BlockPos target=target(world,state,owner,cell);
            best=assembly ? new PartHit(hit,target,owner,cell.toImmutable()) : hit;
        }
        return best;
    }

    private static BlockPos target(BlockView world,BlockState state,BlockPos owner,BlockPos cell) {
        if ((state.getBlock() instanceof LanternBlock || state.getBlock() instanceof GlauxBlock) && cell.getY()!=owner.getY()) {
            var part=owner.withY(cell.getY());
            if (DecorAssemblyShapes.isOwnedHelper(world.getBlockState(part),part,owner,state)) return part;
        }
        return owner;
    }

    /** The normal owner is used for interaction; the highlight uses the actual struck piece and live geometry. */
    public static final class PartHit extends BlockHitResult {
        private final BlockPos owner, cell;
        private PartHit(BlockHitResult hit,BlockPos target,BlockPos owner,BlockPos cell) {
            super(hit.getPos(),hit.getSide(),target,hit.isInsideBlock());
            this.owner=owner;
            this.cell=cell;
        }
        public VoxelShape outline(BlockView world) {
            return outline(world, UnaryOperator.identity());
        }

        /** Allows the renderer to cache the cell-local shape before translating it to the hit target. */
        public VoxelShape outline(BlockView world, UnaryOperator<VoxelShape> displayShape) {
            var state=world.getBlockState(owner);
            if (!DecorAssemblyShapes.isAssembly(state)) return VoxelShapes.empty();
            BlockPos offset=cell.subtract(owner);
            var shape=DecorAssemblyShapes.part(world,owner,state,offset.getX(),offset.getY(),offset.getZ(),true);
            BlockPos relative=cell.subtract(getBlockPos());
            return displayShape.apply(shape).offset(relative.getX(),relative.getY(),relative.getZ());
        }
    }

    public record Collision(BlockPos owner,VoxelShape shape) {}

    public static List<Collision> collisions(BlockView world,Box box,ShapeContext context,boolean suffocation) {
        var cells=FinialRaycast.intersecting(world,box);
        if (cells.isEmpty()) return List.of();
        var query=VoxelShapes.cuboid(box);
        var hits=new ArrayList<Collision>();
        var visited=new LongOpenHashSet();
        for (var entry:cells) {
            var cell=BlockPos.fromLong(entry.pos());
            var current=world instanceof World real && !real.isChunkLoaded(cell)
                    ? net.minecraft.block.Blocks.AIR.getDefaultState() : world.getBlockState(cell);
            for (long key:entry.owners()) {
                var owner=BlockPos.fromLong(key);
                var state=world.getBlockState(owner);
                if (!candidate(state) || suffocation && !state.shouldSuffocate(world,owner)) continue;
                VoxelShape shape;
                BlockPos origin;
                if (DecorAssemblyShapes.isAssembly(state)) {
                    if (DecorAssemblyShapes.isOwnedHelper(current,cell,owner,state)) continue;
                    origin=cell;
                    shape=DecorAssemblyShapes.part(world,owner,state,cell.getX()-owner.getX(),cell.getY()-owner.getY(),
                            cell.getZ()-owner.getZ(),false);
                } else {
                    if (!visited.add(key)) continue;
                    if (box.intersects(owner.getX(),owner.getY(),owner.getZ(),owner.getX()+1,owner.getY()+1,owner.getZ()+1))
                        continue; // Both native sweepers always visit a resident cell intersected by the query.
                    origin=owner;
                    shape=state.getCollisionShape(world,owner,context);
                }
                if (shape.isEmpty()) continue;
                var absolute=shape.offset(origin.getX(),origin.getY(),origin.getZ());
                if (VoxelShapes.matchesAnywhere(query,absolute,BooleanBiFunction.AND)) hits.add(new Collision(target(world,state,owner,cell),absolute));
            }
        }
        return hits;
    }
}
