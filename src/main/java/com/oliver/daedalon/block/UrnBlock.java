package com.oliver.daedalon.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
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
import org.jetbrains.annotations.Nullable;

public final class UrnBlock extends Block {
    public static final BooleanProperty OFFSET = BooleanProperty.of("offset");
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final EnumProperty<UrnSize> SIZE =
            EnumProperty.of("size", UrnSize.class);

    private final UrnStyle style;

    public UrnBlock(Settings settings, UrnStyle style) {
        super(settings);
        this.style = style;
        setDefaultState(getStateManager().getDefaultState()
                .with(SIZE, UrnSize.MEDIUM)
                .with(OFFSET, false)
                .with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(SIZE, OFFSET, FACING);
    }

    @Override
    public @Nullable BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(
                FACING,
                context.getHorizontalPlayerFacing()
        );
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override
    public VoxelShape getOutlineShape(
            BlockState state,
            BlockView world,
            BlockPos pos,
            ShapeContext context
    ) {
        return collisionShapeFor(style, state.get(SIZE), state.get(OFFSET), state.get(FACING));
    }

    @Override
    public VoxelShape getRaycastShape(BlockState state, BlockView world, BlockPos pos) {
        return collisionShapeFor(style, state.get(SIZE), state.get(OFFSET), state.get(FACING));
    }

    @Override
    public VoxelShape getCollisionShape(
            BlockState state,
            BlockView world,
            BlockPos pos,
            ShapeContext context
    ) {
        return collisionShapeFor(style, state.get(SIZE), state.get(OFFSET), state.get(FACING));
    }

    @Override
    public VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return VoxelShapes.empty();
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    static VoxelShape collisionShapeFor(UrnStyle style, UrnSize size, boolean offset, Direction facing) {
        return MeshVoxelShapes.pose(style.resourceStem(), DecorShapeTransforms.horizontalIndex(facing) * 2,
                size.scale(), size.scale(), size.scale(),
                .5 + (offset ? facing.getOffsetX() * DecorShapeTransforms.OFFSET_DISTANCE : 0),
                offset ? DecorShapeTransforms.OFFSET_BASE_Y : 0,
                .5 + (offset ? facing.getOffsetZ() * DecorShapeTransforms.OFFSET_DISTANCE : 0));
    }

    public enum UrnStyle {
        KONCHE("konche", "Konche"),
        DIOTA("diota", "Diota"),
        KYLIX("kylix", "Kylix"),
        KALYX("kalyx", "Kalyx"),
        AMPHORA("amphora", "Amphora"),
        LEKYTHOS("lekythos", "Lekythos"),
        PELIKE("pelike", "Pelike"),
        PITHOS("pithos", "Pithos"),
        RHABDOS("rhabdos", "Rhabdos"),
        SALPINX("salpinx", "Salpinx"),
        STAMNOS("stamnos", "Stamnos");

        private final String shapeId;
        private final String displayName;
        private final String resourceStem;

        UrnStyle(String shapeId, String displayName) {
            this.shapeId = shapeId;
            this.displayName = displayName;
            this.resourceStem = "urn_" + shapeId;
        }

        public String shapeId() {
            return shapeId;
        }

        public String displayName() {
            return displayName;
        }

        public String resourceStem() {
            return resourceStem;
        }

        public static UrnStyle fromId(String shapeId) {
            for (UrnStyle style : values()) {
                if (style.shapeId.equals(shapeId)
                        || style.resourceStem.equals(shapeId)) {
                    return style;
                }
            }
            throw new IllegalArgumentException("Unknown urn style: " + shapeId);
        }
    }

    public enum UrnSize implements StringIdentifiable {
        SMALL("small", 0.6156F),
        MEDIUM("medium", 1.0F),
        LARGE("large", 1.3844F);

        private final String serializedName;
        private final float scale;

        UrnSize(String serializedName, float scale) {
            this.serializedName = serializedName;
            this.scale = scale;
        }

        public float scale() {
            return scale;
        }

        @Override
        public String asString() {
            return serializedName;
        }

        @Override
        public String toString() {
            return serializedName;
        }
    }
}
