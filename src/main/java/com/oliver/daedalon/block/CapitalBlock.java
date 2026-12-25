package com.oliver.daedalon.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.Hand;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.util.function.BooleanBiFunction;

/** A circular-shaft capital with standard and two-block-wide placement. */
public class CapitalBlock extends Block {
    public static final EnumProperty<CapitalOrientation> ORIENTATION = EnumProperty.of(
            "capital_orientation", CapitalOrientation.class,
            CapitalOrientation.STRAIGHT, CapitalOrientation.DIAGONAL);
    public static final EnumProperty<CapitalOrientation> IONIC_ORIENTATION = EnumProperty.of(
            "capital_orientation", CapitalOrientation.class);
    public static final EnumProperty<Size> SIZE = EnumProperty.of("size", Size.class);
    public static final EnumProperty<CapitalTransition> SUPPORT = EnumProperty.of("capital_support", CapitalTransition.class);
    private final Style style;

    protected CapitalBlock(Settings settings, Style style) {
        super(settings);
        this.style = style;
        setDefaultState(getStateManager().getDefaultState()
                .with(orientationProperty(), CapitalOrientation.STRAIGHT)
                .with(SIZE, Size.STANDARD).with(SUPPORT, CapitalTransition.NONE));
    }

    public static CapitalBlock create(Settings settings, Style style) {
        return style == Style.GREEK_IONIC ? new Ionic(settings) : new CapitalBlock(settings, style);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(ORIENTATION, SIZE, SUPPORT);
    }

    public EnumProperty<CapitalOrientation> orientationProperty() {
        return style == Style.GREEK_IONIC ? IONIC_ORIENTATION : ORIENTATION;
    }

    public CapitalOrientation orientation(BlockState state) {
        return state.get(orientationProperty());
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
        int degrees = switch (rotation) {
            case CLOCKWISE_90 -> 90;
            case CLOCKWISE_180 -> 180;
            case COUNTERCLOCKWISE_90 -> -90;
            default -> 0;
        };
        Direction facing = state.get(SUPPORT).pilasterFacing();
        if (facing != null) state = state.with(SUPPORT, CapitalTransition.pilaster(rotation.rotate(facing)));
        return state.with(orientationProperty(), orientation(state).turn(degrees, style == Style.GREEK_IONIC));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        Direction facing = state.get(SUPPORT).pilasterFacing();
        if (facing != null) state = state.with(SUPPORT, CapitalTransition.pilaster(mirror.apply(facing)));
        if (mirror == BlockMirror.NONE) return state;
        CapitalOrientation orientation = orientation(state);
        int reflectedAngle = (mirror == BlockMirror.LEFT_RIGHT ? 180 : 0) - orientation.degrees;
        return state.with(orientationProperty(),
                orientation.turn(reflectedAngle - orientation.degrees, style == Style.GREEK_IONIC));
    }

    // State properties are declared during Block construction, before instance fields exist.
    private static final class Ionic extends CapitalBlock {
        private Ionic(Settings settings) { super(settings, Style.GREEK_IONIC); }

        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            builder.add(IONIC_ORIENTATION, SIZE, SUPPORT);
        }
    }

    @Override
    public VoxelShape getOutlineShape(
            BlockState state,
            BlockView world,
            BlockPos pos,
            ShapeContext context
    ) {
        return shapeForCell(state, 0, 0, 0);
    }

    @Override
    public VoxelShape getCollisionShape(
            BlockState state,
            BlockView world,
            BlockPos pos,
            ShapeContext context
    ) {
        return shapeForCell(state, 0, 0, 0);
    }

    @Override
    public VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return VoxelShapes.empty();
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    public Style style() {
        return style;
    }

    public enum Size implements StringIdentifiable {
        STANDARD("standard"), DOUBLE("double");
        private final String id;
        Size(String id) { this.id = id; }
        @Override public String asString() { return id; }
    }

    public VoxelShape shapeForCell(BlockState state, int x, int y, int z) {
        return style.shape(orientation(state), geometrySupport(state), state.get(SIZE), x, y, z);
    }

    public static CapitalTransition geometrySupport(BlockState state) {
        var s = state.get(SUPPORT);
        return s.isPilaster() && state.get(SIZE) != Size.STANDARD ? CapitalTransition.NONE : s;
    }

    public float fitScale(BlockState state) {
        return CapitalFit.scale(style.styleId(), geometrySupport(state), state.get(SIZE));
    }

    /** Full render envelope, independently of the cells reserved for placement and collision. */
    public Box renderedBounds(BlockState state) {
        return style.renderBounds[orientation(state).ordinal()][geometrySupport(state).ordinal()][state.get(SIZE).ordinal()];
    }

    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        Size size = CapitalSupportPlacement.isLargeColumnTop(context.getWorld(), context.getBlockPos())
                || context.getPlayer() != null && context.getPlayer().isSneaking()
                ? Size.DOUBLE : Size.STANDARD;
        BlockState state = getDefaultState().with(SIZE, size);
        if (style == Style.GREEK_IONIC && context.getPlayer() != null) {
            // The authored front points south.
            int degrees = (int) context.getHorizontalPlayerFacing().getOpposite().asRotation();
            state = state.with(IONIC_ORIENTATION, CapitalOrientation.STRAIGHT.turn(degrees, true));
        }
        state = CapitalSupportPlacement.fitted(state, context.getWorld(), context.getBlockPos());
        return size == Size.STANDARD || canOccupy(context.getWorld(), context.getBlockPos()) ? state : null;
    }

    @Override public BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighbour,
            WorldAccess world, BlockPos pos, BlockPos neighbourPos) {
        return direction == Direction.DOWN ? CapitalSupportPlacement.fitted(state, world, pos) : state;
    }

    /** Placement, commands and helper support changes all use the same bounded refresh. */
    public static void refreshSupport(WorldAccess world, BlockPos pos, BlockState state) {
        if (world instanceof World level && !level.isClient && state.getBlock() instanceof CapitalBlock) {
            BlockState fitted = CapitalSupportPlacement.fitted(state, world, pos);
            if (fitted != state) world.setBlockState(pos, fitted, Block.NOTIFY_ALL);
        }
    }

    public static boolean canOccupy(WorldAccess world, BlockPos anchor) {
        for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            if (x == 0 && y == 0 && z == 0) continue;
            BlockPos pos = anchor.add(x, y, z);
            if (world.isOutOfHeightLimit(pos) || !world.getWorldBorder().contains(pos)) return false;
        }
        return true;
    }

    public boolean canChangeSize(WorldAccess world,BlockPos anchor,BlockState updatedState) {
        return updatedState.get(SIZE)!=Size.DOUBLE || canOccupy(world,anchor);
    }

    private static void sync(World world, BlockPos anchor, BlockState state) {
        for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            if (x == 0 && y == 0 && z == 0) continue;
            BlockPos pos = anchor.add(x, y, z);
            BlockState existing = world.getBlockState(pos);
            if (state.get(SIZE) == Size.DOUBLE) {
                if (existing.isAir()) world.setBlockState(pos, com.oliver.daedalon.registry.ModBlocks.capitalPart()
                        .stateForOffset(x, y, z), Block.NOTIFY_ALL);
            } else if (CapitalPartBlock.isOwnedBy(existing, pos, anchor)) {
                world.removeBlock(pos, false);
            }
        }
    }

    @Override public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        super.onBlockAdded(state, world, pos, oldState, notify);
        refreshSupport(world, pos, state);
        if (!world.isClient && state.get(SIZE) == Size.DOUBLE && canOccupy(world, pos)) sync(world, pos, state);
    }

    @Override public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState next, boolean moved) {
        if (!world.isClient && next.isOf(this) && next.get(SIZE) == Size.DOUBLE
                && state.get(SIZE) != Size.DOUBLE && !canOccupy(world, pos)) {
            // Direct edits at build limits cannot reserve cells outside the world.
            world.setBlockState(pos, state, Block.NOTIFY_ALL);
        } else if (!world.isClient && (!next.isOf(this) || next.get(SIZE) != state.get(SIZE))) {
            sync(world, pos, next.isOf(this) ? next : state.with(SIZE, Size.STANDARD));
        }
        super.onStateReplaced(state, world, pos, next, moved);
        if (!world.isClient && next.isOf(this) && world.getBlockState(pos) == next) refreshSupport(world, pos, next);
    }

    @Override public ItemActionResult onUseWithItem(net.minecraft.item.ItemStack usedStack, BlockState state, World world, BlockPos pos,
                                        PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!player.isSneaking() || !player.getStackInHand(hand).isEmpty()) return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Size next = state.get(SIZE) == Size.STANDARD ? Size.DOUBLE : Size.STANDARD;
        if (next == Size.DOUBLE && !canOccupy(world, pos)) {
            return ItemActionResult.FAIL;
        }
        if (!world.isClient) {
            world.setBlockState(pos, CapitalSupportPlacement.fitted(state.with(SIZE, next), world, pos), Block.NOTIFY_ALL);
        }
        return ItemActionResult.success(world.isClient);
    }

    public enum Style {
        BYZANTINE("byzantine", "Byzantine", 0.970513107, 0.970429544),
        CORINTHIAN("corinthian", "Corinthian", 0.903620366, 0.902639683),
        GOTHIC("gothic", "Gothic", 0.979547970, 0.978666574),
        GREEK_IONIC("greek_ionic", "Greek Ionic", 1.317061573, 0.941511460),
        ROMAN_COMPOSITE("roman_composite", "Roman Composite", 0.912417446, 0.914758735),
        TUSCAN("tuscan", "Tuscan", 0.992720929, 1.000345088);

        private final String styleId;
        private final String displayName;
        private final String resourceStem;
        private final int supports = CapitalTransition.values().length;
        private final int sizes = Size.values().length;
        private final AtomicReferenceArray<VoxelShape> shapes =
                new AtomicReferenceArray<>(CapitalOrientation.values().length * supports * sizes);
        private final Box[][][] renderBounds;

        Style(String styleId, String displayName, double width, double depth) {
            this.styleId = styleId;
            this.displayName = displayName;
            this.resourceStem = "capital_" + styleId;
            this.renderBounds = new Box[CapitalOrientation.values().length][CapitalTransition.values().length][Size.values().length];
            for (CapitalOrientation orientation : CapitalOrientation.values()) {
                for (CapitalTransition transition : CapitalTransition.values()) {
                    for (Size size : Size.values()) {
                        var profile = transition == CapitalTransition.NONE || transition.isPilaster() ? null : transition.profile(size);
                        Box bounds = CapitalFit.bounds(width, depth, orientation, size, CapitalFit.scale(styleId, transition, size));
                        if (transition.isPilaster() && size == Size.STANDARD)
                            bounds = CapitalPilaster.placed(bounds.union(new Box(0,0,0,1,CapitalPilaster.SEAT,1)),
                                    transition.pilasterFacing(),0);
                        if (profile != null) {
                            double multiple = size == Size.DOUBLE ? 2 : 1;
                            bounds = bounds.union(new Box(profile.minX() * multiple, 0, profile.minZ() * multiple,
                                    profile.maxX() * multiple, CapitalTransition.HEIGHT * multiple, profile.maxZ() * multiple));
                        }
                        renderBounds[orientation.ordinal()][transition.ordinal()][size.ordinal()] = bounds;
                    }
                }
            }
        }

        public String styleId() {
            return styleId;
        }

        public String displayName() {
            return displayName;
        }

        public String resourceStem() {
            return resourceStem;
        }

        private VoxelShape shape(CapitalOrientation orientation, CapitalTransition transition, Size size, int x, int y, int z) {
            int index = (orientation.ordinal() * supports + transition.ordinal()) * sizes + size.ordinal();
            VoxelShape shape = shapes.get(index);
            if (shape == null) {
                shapes.compareAndSet(index, null, buildShape(orientation, transition, size));
                shape = shapes.get(index);
            }
            return DecorShapeCells.part(shape, x, y, z);
        }

        private VoxelShape buildShape(CapitalOrientation orientation, CapitalTransition support, Size size) {
            double top = size == Size.DOUBLE ? 2 : 1;
            double scale = top * CapitalFit.scale(styleId, support, size);
            boolean half = support.isPilaster() && size == Size.STANDARD;
            double heightScale = half ? CapitalPilaster.BODY_SCALE : scale;
            VoxelShape body = MeshVoxelShapes.pose(resourceStem, orientation.degrees / 45,
                    scale, heightScale, scale, top * .5, top - heightScale, top * .5);
            if (half) {
                var d = support.pilasterFacing();
                var clip = CapitalPilaster.placed(body.getBoundingBox(),d,CapitalPilaster.SEAT);
                body = VoxelShapes.combine(body.offset(-.5*d.getOffsetX(),0,-.5*d.getOffsetZ()),
                        VoxelShapes.cuboid(clip),BooleanBiFunction.AND);
            }
            return support == CapitalTransition.NONE ? body : VoxelShapes.combine(
                    body, CapitalCollarShapes.shape(support, size), BooleanBiFunction.OR);
        }
    }
}
