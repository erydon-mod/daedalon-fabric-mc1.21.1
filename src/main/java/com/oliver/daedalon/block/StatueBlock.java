package com.oliver.daedalon.block;

import net.minecraft.block.Block;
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

import java.util.Objects;

/**
 * Shared placed-state and transform profile for Daedalon's multi-height statues.
 * Each statue supplies its source-facing direction, fitted-mesh support point,
 * and the geometry compiled from its three-block source mesh.
 */
public abstract class StatueBlock extends Block {
    public static final EnumProperty<DecorOrientation> ORIENTATION = DecorOrientation.PROPERTY;
    public static final BooleanProperty OFFSET = BooleanProperty.of("offset");
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final EnumProperty<StatueSize> SIZE =
            EnumProperty.of("size", StatueSize.class);

    private static final Direction[] HORIZONTAL_DIRECTIONS = {
            Direction.NORTH,
            Direction.EAST,
            Direction.SOUTH,
            Direction.WEST
    };

    private final Profile profile;

    protected StatueBlock(Settings settings, Profile profile) {
        super(settings);
        this.profile = Objects.requireNonNull(profile, "profile");
        setDefaultState(getStateManager().getDefaultState()
                .with(SIZE, StatueSize.MEDIUM)
                .with(OFFSET, false)
                .with(ORIENTATION, DecorOrientation.STRAIGHT)
                .with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(SIZE, OFFSET, FACING, ORIENTATION);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        Direction look = context.getHorizontalPlayerFacing();
        // FACING also selects the alcove offset direction. The sculpture looks
        // back towards its owner cell, so a fresh centred placement still faces
        // the player when its saved facing follows the player's look.
        return getDefaultState().with(FACING, look);
    }

    public final StatueSize effectiveSize(BlockState state) {
        return state.get(SIZE);
    }

    @Override
    public VoxelShape getOutlineShape(
            BlockState state,
            BlockView world,
            BlockPos pos,
            ShapeContext context
    ) {
        return profile.collisionShapeFor(effectiveSize(state), state.get(OFFSET), state.get(FACING), state.get(ORIENTATION));
    }

    @Override
    public VoxelShape getRaycastShape(BlockState state, BlockView world, BlockPos pos) {
        return profile.collisionShapeFor(effectiveSize(state), state.get(OFFSET), state.get(FACING), state.get(ORIENTATION));
    }

    @Override
    public VoxelShape getCollisionShape(
            BlockState state,
            BlockView world,
            BlockPos pos,
            ShapeContext context
    ) {
        return profile.collisionShapeFor(effectiveSize(state), state.get(OFFSET), state.get(FACING), state.get(ORIENTATION));
    }

    @Override
    public VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return VoxelShapes.empty();
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.with(FACING, state.get(ORIENTATION).mirrorFacing(state.get(FACING), mirror));
    }

    public final float modelSupportCenterX() {
        return profile.modelSupportCenterX();
    }

    public final float modelGroundContactY() {
        return profile.modelGroundContactY();
    }

    public final float modelSupportCenterZ() {
        return profile.modelSupportCenterZ();
    }

    public final int rotationStepsFromSource(Direction facing) {
        return profile.rotationStepsFromSource(facing);
    }

    public final int rotationStepsForPose(Direction facing, boolean offset) {
        return profile.rotationStepsForPose(facing, offset);
    }

    public final Profile statueProfile() {
        return profile;
    }

    protected static Profile createProfile(
            Direction sourceFacing,
            float modelSupportCenterX,
            float modelGroundContactY,
            float modelSupportCenterZ,
            String mesh
    ) {
        return new Profile(
                sourceFacing,
                modelSupportCenterX,
                modelGroundContactY,
                modelSupportCenterZ,
                mesh
        );
    }

    /** Retain the published extension point for third-party statues with explicitly supplied shapes. */
    protected static Profile createProfile(Direction sourceFacing, float supportX, float groundY,
                                           float supportZ, VoxelShape shape) {
        return new Profile(sourceFacing, supportX, groundY, supportZ, shape);
    }

    protected static int rotationSteps(Direction sourceFacing, Direction facing) {
        if (sourceFacing.getAxis().isVertical() || facing.getAxis().isVertical()) {
            throw new IllegalArgumentException("Statue facing must be horizontal");
        }
        return Math.floorMod(
                horizontalClockwiseIndex(facing)
                        - horizontalClockwiseIndex(sourceFacing),
                HORIZONTAL_DIRECTIONS.length
        );
    }

    private static int horizontalClockwiseIndex(Direction direction) {
        return switch (direction) {
            case NORTH -> 0;
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> throw new IllegalArgumentException(
                    "Statue facing must be horizontal: " + direction
            );
        };
    }

    private static int horizontalIndex(Direction direction) {
        return horizontalClockwiseIndex(direction);
    }

    /**
     * Immutable geometry profile shared by every material variant in one
     * statue family. Its straight and diagonal collision shapes are built only once.
     */
    public static final class Profile {
        private final Direction sourceFacing;
        private final float modelSupportCenterX;
        private final float modelGroundContactY;
        private final float modelSupportCenterZ;
        private final String mesh;
        private final VoxelShape suppliedShape;
        private final java.util.Map<Integer,VoxelShape> suppliedPoses;

        private Profile(
                Direction sourceFacing,
                float modelSupportCenterX,
                float modelGroundContactY,
                float modelSupportCenterZ,
                String mesh
        ) {
            this(sourceFacing, modelSupportCenterX, modelGroundContactY, modelSupportCenterZ, mesh, null);
        }

        private Profile(Direction facing, float x, float y, float z, VoxelShape shape) {
            this(facing,x,y,z,null,Objects.requireNonNull(shape));
        }

        private Profile(Direction sourceFacing, float modelSupportCenterX, float modelGroundContactY,
                        float modelSupportCenterZ, String mesh, VoxelShape suppliedShape) {
            if (sourceFacing.getAxis().isVertical()) {
                throw new IllegalArgumentException(
                        "Statue source facing must be horizontal"
                );
            }
            this.sourceFacing = sourceFacing;
            this.modelSupportCenterX = modelSupportCenterX;
            this.modelGroundContactY = modelGroundContactY;
            this.modelSupportCenterZ = modelSupportCenterZ;
            this.mesh = mesh;
            this.suppliedShape = suppliedShape;
            this.suppliedPoses = suppliedShape == null ? null : new java.util.concurrent.ConcurrentHashMap<>();
        }

        public float modelSupportCenterX() {
            return modelSupportCenterX;
        }

        public float modelGroundContactY() {
            return modelGroundContactY;
        }

        public float modelSupportCenterZ() {
            return modelSupportCenterZ;
        }

        public int rotationStepsFromSource(Direction facing) {
            return rotationSteps(sourceFacing, facing);
        }

        /** Saved facing selects the offset; the physical front looks back at the owner. */
        public int rotationStepsForPose(Direction facing, boolean offset) {
            // EAST is the published Spartan's historical source-frame label,
            // although its reviewed OBJ front is SOUTH. Keep centred legacy
            // poses and the public source-frame API intact; correct its offset
            // poses using the measured front, just like every other sculpture.
            if (sourceFacing == Direction.EAST) {
                return offset ? rotationSteps(Direction.SOUTH, facing.getOpposite())
                        : rotationStepsFromSource(facing);
            }
            return rotationStepsFromSource(facing.getOpposite());
        }

        private VoxelShape collisionShapeFor(StatueSize size, boolean offset, Direction facing, DecorOrientation orientation) {
            if (suppliedShape != null) {
                int key = ((size.ordinal()*4+horizontalIndex(facing))*2+orientation.ordinal())*2+(offset?1:0);
                return suppliedPoses.computeIfAbsent(key, ignored -> suppliedPose(size, offset, facing, orientation));
            }
            int turns = rotationStepsForPose(facing, offset) * 2 + orientation.ordinal();
            float scale = size.scale();
            float dx = (.5F - modelSupportCenterX) * scale;
            float dz = (.5F - modelSupportCenterZ) * scale;
            double x = .5 + DecorOrientation.rotateX(dx, dz, turns);
            double z = .5 + DecorOrientation.rotateZ(dx, dz, turns);
            double baseY = -modelGroundContactY * scale;
            if (offset) {
                x += DecorOrientation.rotateX(facing.getOffsetX(), facing.getOffsetZ(), orientation.ordinal()) * DecorShapeTransforms.OFFSET_DISTANCE;
                z += DecorOrientation.rotateZ(facing.getOffsetX(), facing.getOffsetZ(), orientation.ordinal()) * DecorShapeTransforms.OFFSET_DISTANCE;
                baseY += DecorShapeTransforms.OFFSET_BASE_Y;
            }
            return MeshVoxelShapes.pose(mesh, turns, scale, scale, scale, x, baseY, z);
        }

        private VoxelShape suppliedPose(StatueSize size, boolean offset, Direction facing, DecorOrientation orientation) {
            float scale=size.scale();
            VoxelShape[] scaled={VoxelShapes.empty()};
            suppliedShape.forEachBox((a,b,c,d,e,f) -> scaled[0]=VoxelShapes.union(scaled[0], VoxelShapes.cuboid(
                    .5+(a-modelSupportCenterX)*scale, (b-modelGroundContactY)*scale, .5+(c-modelSupportCenterZ)*scale,
                    .5+(d-modelSupportCenterX)*scale, (e-modelGroundContactY)*scale, .5+(f-modelSupportCenterZ)*scale)));
            VoxelShape shape=scaled[0];
            for(int i=0;i<rotationStepsForPose(facing,offset);i++) shape=DecorShapeTransforms.rotateClockwise(shape);
            if(orientation==DecorOrientation.DIAGONAL) shape=DecorShapeTransforms.diagonal(shape);
            if (!offset) return shape;
            return shape.offset(DecorOrientation.rotateX(facing.getOffsetX(),facing.getOffsetZ(),orientation.ordinal())*DecorShapeTransforms.OFFSET_DISTANCE,
                    DecorShapeTransforms.OFFSET_BASE_Y,
                    DecorOrientation.rotateZ(facing.getOffsetX(),facing.getOffsetZ(),orientation.ordinal())*DecorShapeTransforms.OFFSET_DISTANCE);
        }
    }

    public enum StatueSize implements StringIdentifiable {
        SMALL("small", 1),
        MEDIUM("medium", 2),
        LARGE("large", 3);

        private final int heightInBlocks;
        private final String serializedName;

        StatueSize(String serializedName, int heightInBlocks) {
            this.heightInBlocks = heightInBlocks;
            this.serializedName = serializedName;
        }

        public int heightInBlocks() {
            return heightInBlocks;
        }

        public float scale() {
            return heightInBlocks / 3.0F;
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
