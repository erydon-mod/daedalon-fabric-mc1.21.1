package com.oliver.daedalon.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A vertical stack with an automatic foot and a taper in its uppermost eight cells. */
public final class EntasisColumnBlock extends Block {
    private static final int TAPER_LIMIT = EntasisProfile.MAX_TAPER_BLOCKS;
    private static final double[] SHAFT_HEIGHTS = {0, 0.25, 0.5, 0.75, 1};
    private static final double[] BASE_HEIGHTS = {EntasisProfile.PLINTH_HEIGHT,
            (EntasisProfile.PLINTH_HEIGHT + EntasisProfile.MOULDING_TOP) * 0.5,
            EntasisProfile.MOULDING_TOP, 0.5, 0.75, 1};
    public static final IntProperty SLICE = IntProperty.of("slice", EntasisProfile.STRAIGHT, EntasisProfile.MAX_SLICE);
    public static final BooleanProperty BASE = BooleanProperty.of("base");
    private static final VoxelShape PLINTH = box(EntasisProfile.PLINTH_HALF_WIDTH, EntasisProfile.PLINTH_HALF_WIDTH,
            0, EntasisProfile.PLINTH_HEIGHT);
    private static final VoxelShape SHAFT_COLLISION = roundBand(EntasisProfile.FULL_RADIUS, 0, 1);
    private static final VoxelShape BASE_COLLISION = VoxelShapes.union(SHAFT_COLLISION, PLINTH);
    private static final VoxelShape[][] OUTLINES = createOutlines();

    public EntasisColumnBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(SLICE, EntasisProfile.slice(1, 0)).with(BASE, true));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(SLICE, BASE);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return resolveCell(context.getWorld(), context.getBlockPos(), getDefaultState());
    }

    @Override
    public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState previous, boolean moved) {
        super.onBlockAdded(state, world, pos, previous, moved);
        if (world.isClient) return;

        if (!previous.isOf(this)) {
            refreshRun(world, pos, pos.getY());
        } else {
            // Explicit state copies can overwrite a slice without changing which cells are connected.
            BlockState resolved = resolveCell(world, pos, state);
            if (resolved != state) world.setBlockState(pos, resolved, Block.NOTIFY_ALL);
        }
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState next, boolean moved) {
        super.onStateReplaced(state, world, pos, next, moved);
        if (world.isClient || next.isOf(this)) return;

        refreshRun(world, pos.down(), pos.getY());
        refreshRun(world, pos.up(), pos.getY());
    }

    private BlockState resolveCell(BlockView world, BlockPos pos, BlockState state) {
        int bottom = runEnd(world, pos, Direction.DOWN, TAPER_LIMIT);
        int top = runEnd(world, pos, Direction.UP, TAPER_LIMIT);
        return profiled(state, pos.getY(), bottom, top);
    }

    private void refreshRun(World world, BlockPos seed, int editedY) {
        if (world.getBlockState(seed).isOf(this)) refreshRun(world, seed, editedY, editedY, true);
    }

    static void refreshEditedRange(World world, BlockPos start, int length) {
        // Include both surviving ends of a split. A paste can contain air, or several finishes.
        int low = start.getY();
        int high = low + length - 1;
        BlockPos.Mutable seed = start.mutableCopy();
        for (int y = low - 1; y <= high + 1; y++) {
            seed.setY(y);
            if (world.getBlockState(seed).getBlock() instanceof EntasisColumnBlock column) {
                y = column.refreshRun(world, seed, low, high, false);
            }
        }
    }

    private int refreshRun(World world, BlockPos seed, int low, int high, boolean placement) {
        // Only the nearest eight cells on each side can change. Read a further eight
        // to decide where a short taper starts, regardless of the full shaft height.
        int bottom = runEnd(world, seed, Direction.DOWN, 2 * TAPER_LIMIT + seed.getY() - low);
        int top = runEnd(world, seed, Direction.UP, 2 * TAPER_LIMIT + high - seed.getY());
        int first = Math.max(bottom, low - TAPER_LIMIT);
        int last = Math.min(top, high + TAPER_LIMIT);
        BlockPos.Mutable cursor = seed.mutableCopy();
        for (int y = first; y <= last; y++) {
            cursor.setY(y);
            BlockState state = world.getBlockState(cursor);
            if (!state.isOf(this)) continue;
            BlockState resolved = profiled(state, y, bottom, top);
            if (resolved == state) continue;
            // Preserve normal notifications at the placement itself. The other
            // changes are derived states and update the mesh without cascading.
            int flags = placement && y == low ? Block.NOTIFY_ALL : Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
            world.setBlockState(cursor.toImmutable(), resolved, flags);
        }
        return top;
    }

    private int runEnd(BlockView world, BlockPos start, Direction direction, int distance) {
        BlockPos.Mutable cursor = start.mutableCopy();
        for (int step = 0; step < distance; step++) {
            cursor.move(direction);
            if (!world.getBlockState(cursor).isOf(this)) return cursor.getY() - direction.getOffsetY();
        }
        return cursor.getY();
    }

    private static BlockState profiled(BlockState state, int y, int bottom, int top) {
        int taperBottom = Math.max(bottom, top - TAPER_LIMIT + 1);
        int slice = y < taperBottom ? EntasisProfile.STRAIGHT
                : EntasisProfile.slice(top - taperBottom + 1, y - taperBottom);
        return state.with(SLICE, slice).with(BASE, y == bottom);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return OUTLINES[state.get(BASE) ? 1 : 0][state.get(SLICE)];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        // Constant width between blocks keeps the visible taper from becoming a staircase.
        return state.get(BASE) ? BASE_COLLISION : SHAFT_COLLISION;
    }

    @Override
    public VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return VoxelShapes.empty();
    }

    private static VoxelShape[][] createOutlines() {
        VoxelShape[][] shapes = new VoxelShape[2][EntasisProfile.MAX_SLICE + 1];
        for (int slice = EntasisProfile.STRAIGHT; slice <= EntasisProfile.MAX_SLICE; slice++) {
            shapes[0][slice] = shaftOutline(slice, false);
            shapes[1][slice] = shaftOutline(slice, true);
        }
        return shapes;
    }

    private static VoxelShape shaftOutline(int slice, boolean base) {
        VoxelShape shape = base ? PLINTH : VoxelShapes.empty();
        double[] heights = base ? BASE_HEIGHTS : SHAFT_HEIGHTS;
        for (int band = 1; band < heights.length; band++) {
            double bottom = heights[band - 1];
            double top = heights[band];
            double middle = (bottom + top) * 0.5;
            double radius = EntasisProfile.radius(slice, middle);
            if (base) radius = Math.max(radius, EntasisProfile.baseRadius(middle));
            shape = VoxelShapes.union(shape, roundBand(radius, bottom, top));
        }
        return shape;
    }

    private static VoxelShape roundBand(double radius, double bottom, double top) {
        return VoxelShapes.union(box(radius * 0.5, radius, bottom, top),
                box(radius * 0.85, radius * 0.85, bottom, top), box(radius, radius * 0.5, bottom, top));
    }

    private static VoxelShape box(double halfX, double halfZ, double bottom, double top) {
        return VoxelShapes.cuboid(0.5 - halfX, bottom, 0.5 - halfZ, 0.5 + halfX, top, 0.5 + halfZ);
    }
}
