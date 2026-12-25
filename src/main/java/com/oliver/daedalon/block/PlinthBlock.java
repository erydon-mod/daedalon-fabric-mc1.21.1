package com.oliver.daedalon.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.Waterloggable;
import net.minecraft.item.Item;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldAccess;

import java.util.List;

/** Half-, one-, and two-metre plinths that can also control a fountain assembly. */
public final class PlinthBlock extends Block implements Waterloggable {
    public static final EnumProperty<Size> SIZE = EnumProperty.of("size", Size.class);
    public static final BooleanProperty OFFSET = BooleanProperty.of("offset");
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final BooleanProperty WATERLOGGED = Properties.WATERLOGGED;

    private final Style style;
    private final String fountainMaterialKey;

    /** Decorative metal plinths retain placement controls without fountain attachments. */
    public PlinthBlock(Settings settings, Style style) {
        this(settings, style, null);
    }

    public PlinthBlock(Settings settings, Style style, String fountainMaterialKey) {
        super(settings.dynamicBounds());
        this.style = style;
        if (fountainMaterialKey != null && fountainMaterialKey.isBlank()) {
            throw new IllegalArgumentException("Fountain material key must not be blank");
        }
        this.fountainMaterialKey = fountainMaterialKey;
        setDefaultState(getStateManager().getDefaultState()
                .with(SIZE, Size.MEDIUM)
                .with(OFFSET, false)
                .with(FACING, Direction.NORTH)
                .with(WATERLOGGED, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(SIZE, OFFSET, FACING, WATERLOGGED);
    }

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
        super.appendTooltip(stack, context, tooltip, type);
        if (!supportsFountains()) return;
        tooltip.add(Text.translatable("tooltip.daedalon.plinth.fountain").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.daedalon.plinth.fountain_use").formatted(Formatting.GRAY));
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(FACING, context.getHorizontalPlayerFacing())
                .with(WATERLOGGED, context.getWorld().getFluidState(context.getBlockPos()).getFluid() == Fluids.WATER);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.get(WATERLOGGED) ? Fluids.WATER.getStill(false) : super.getFluidState(state);
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction direction,
                                                BlockState neighborState, WorldAccess world,
                                                BlockPos pos, BlockPos neighborPos) {
        if (state.get(WATERLOGGED)) {
            world.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
        }
        return super.getStateForNeighborUpdate(state, direction, neighborState, world, pos, neighborPos);
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return rotate(state, mirror.getRotation(state.get(FACING)));
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state,
                                      BlockView world,
                                      BlockPos pos,
                                      ShapeContext context) {
        return shape(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state,
                                        BlockView world,
                                        BlockPos pos,
                                        ShapeContext context) {
        return shape(state);
    }

    @Override
    public VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return VoxelShapes.empty();
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    public double connectionRise(BlockState state) {
        return state.get(SIZE).height();
    }

    public VoxelShape assemblyCollisionShape(BlockState state) {
        float scale = state.get(SIZE).renderScale();
        return MeshVoxelShapes.pose(style.resourceStem(), DecorShapeTransforms.horizontalIndex(state.get(FACING)) * 2,
                scale, scale, scale, .5, 0, .5);
    }

    public VoxelShape assemblyOutlineShape(BlockState state, boolean filled) {
        return assemblyCollisionShape(state);
    }

    public Style style() {
        return style;
    }

    /** Only stone/aged plinths have an authored fountain bowl material. */
    public boolean supportsFountains() {
        return fountainMaterialKey != null;
    }

    /** Selects the internal bowl material without creating bowl block or item IDs. */
    public String fountainMaterialKey() {
        if (!supportsFountains()) throw new IllegalStateException("Decorative plinth has no fountain material");
        return fountainMaterialKey;
    }

    private VoxelShape shape(BlockState state) {
        float scale = state.get(SIZE).renderScale();
        Direction facing = state.get(FACING);
        boolean offset = state.get(OFFSET);
        return MeshVoxelShapes.pose(style.resourceStem(), DecorShapeTransforms.horizontalIndex(facing) * 2, scale, scale, scale,
                .5 + (offset ? facing.getOffsetX() * DecorShapeTransforms.OFFSET_DISTANCE : 0),
                offset ? DecorShapeTransforms.OFFSET_BASE_Y : 0,
                .5 + (offset ? facing.getOffsetZ() * DecorShapeTransforms.OFFSET_DISTANCE : 0));
    }

    public enum Size implements StringIdentifiable {
        SMALL("small", 0.25F, 0.5F),
        MEDIUM("medium", 0.5F, 1.0F),
        LARGE("large", 1.0F, 2.0F);

        private final String name;
        private final float renderScale;
        private final float height;

        Size(String name, float renderScale, float height) {
            this.name = name;
            this.renderScale = renderScale;
            this.height = height;
        }

        public float renderScale() {
            return renderScale;
        }

        public float height() {
            return height;
        }

        @Override
        public String asString() {
            return name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum Style {
        ASTRAGALOS("astragalos", "plinth_astragalos", "Astragalos", 0.603108658, 1.0, 0.602949901),
        BATHRON("bathron", "plinth_bathron", "Bathron", 0.811787311, 1.0, 0.812034223),
        KION("kion", "plinth_kion", "Kion", 0.998954339, 1.0, 1.0),
        STEPHANOS("stephanos", "plinth_stephanos", "Stephanos", 0.831943020, 1.0, 0.831934729),
        TRIPHYLLON("triphyllon", "plinth_triphyllon", "Triphyllon", 0.957103561, 1.0, 0.973928089);

        private final String styleId;
        private final String resourceStem;
        private final String displayName;

        Style(String styleId, String resourceStem, String displayName,
              double width, double height, double depth) {
            this.styleId = styleId;
            this.resourceStem = resourceStem;
            this.displayName = displayName;
        }

        public String styleId() {
            return styleId;
        }

        public String resourceStem() {
            return resourceStem;
        }

        public String displayName() {
            return displayName;
        }

        /** Legacy standalone lookup; assembled basins select their matching bowl style. */
        public FountainBowlModel.Style fountainBowlStyle() {
            return FountainBowlModel.Style.GOTHIC;
        }
    }
}
