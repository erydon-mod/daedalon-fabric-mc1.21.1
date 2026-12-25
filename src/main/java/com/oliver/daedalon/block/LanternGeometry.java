package com.oliver.daedalon.block;

import net.minecraft.block.BlockState;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/** Material-independent voxel models for each lantern mount and the two sizes of suspension hardware. */
public final class LanternGeometry {
    private record Shifted(VoxelShape whole, Vec3d offset) {}
    private static final ConcurrentHashMap<Shifted, VoxelShape> PLACED = new ConcurrentHashMap<>();
    private static final VoxelShape[][][][][] WHOLE = new VoxelShape[3][3][2][4][2];
    private static final VoxelShape[][] CHAIN = new VoxelShape[2][2];

    static {
        for (var size : LanternBlock.Size.values()) {
            String suffix = size == LanternBlock.Size.SMALL ? "_small" : "";
            var half = hardware("half_chain" + suffix, .5);
            var full = hardware("full_chain" + suffix, 0);
            var canopy = hardware("canopy" + suffix, 1);
            CHAIN[size.ordinal()][0] = full;
            CHAIN[size.ordinal()][1] = join(full, canopy);
            for (var style : LanternBlock.Style.values()) for (var mount : LanternBlock.Mount.values()) {
                String model = "lantern_" + style.name().toLowerCase(Locale.ROOT) + "_" + mount.asString();
                double scale = size.metres;
                double baseY = mount == LanternBlock.Mount.PIER ? 0
                        : mount == LanternBlock.Mount.WALL ? .5 - scale / 2 : .5 - scale;
                double shift = mount == LanternBlock.Mount.WALL ? -.5 : 0;
                for (Direction face : Direction.Type.HORIZONTAL) {
                    int turn = face.getHorizontal(); // Minecraft indexes the authored south front first.
                    var body = MeshVoxelShapes.pose(model, turn * 2, scale, scale, scale,
                            .5 + face.getOffsetX() * shift, baseY, .5 + face.getOffsetZ() * shift);
                    VoxelShape plain = mount == LanternBlock.Mount.HANGING ? join(body, half) : body;
                    var pair = WHOLE[style.ordinal()][mount.ordinal()][size.ordinal()][turn];
                    pair[0] = plain;
                    pair[1] = mount == LanternBlock.Mount.HANGING ? join(plain, canopy) : plain;
                }
            }
        }
    }

    private LanternGeometry() {}

    private static VoxelShape hardware(String group, double y) {
        return MeshVoxelShapes.pose("lantern_suspension_" + group, 0, 1, 1, 1, .5, y, .5);
    }

    private static VoxelShape join(VoxelShape a, VoxelShape b) {
        return VoxelShapes.combine(a, b, BooleanBiFunction.OR);
    }

    public static LanternBlock.Mount mountForSide(Direction side) {
        return side == Direction.UP ? LanternBlock.Mount.PIER : side == Direction.DOWN
                ? LanternBlock.Mount.HANGING : LanternBlock.Mount.WALL;
    }

    public static Direction facingForSide(Direction side) {
        return side.getAxis().isHorizontal() ? side : Direction.SOUTH;
    }

    public static VoxelShape shape(LanternBlock.Style style, LanternBlock.Mount mount, LanternBlock.Size size,
                                   Direction facing, boolean canopy, boolean lower) {
        return partShape(style, mount, size, facing, canopy, lower ? -1 : 0);
    }

    public static VoxelShape partShape(LanternBlock.Style style, LanternBlock.Mount mount, LanternBlock.Size size,
                                       Direction facing, boolean canopy, int offset) {
        return DecorShapeCells.part(fullShape(style, mount, size, facing, canopy), 0, offset, 0);
    }

    public static VoxelShape fullShape(LanternBlock.Style style, LanternBlock.Mount mount, LanternBlock.Size size,
                                       Direction facing, boolean canopy) {
        return WHOLE[style.ordinal()][mount.ordinal()][size.ordinal()]
                [facing.getHorizontal()][canopy ? 1 : 0];
    }

    static VoxelShape placedWhole(LanternBlock.Style style, BlockState state, Vec3d offset) {
        var whole = fullShape(style, state.get(LanternBlock.MOUNT), state.get(LanternBlock.SIZE),
                state.get(LanternBlock.FACING), state.get(LanternBlock.CANOPY));
        if (offset.equals(Vec3d.ZERO)) return whole;
        return PLACED.computeIfAbsent(new Shifted(whole, offset), key -> whole.offset(offset.x, offset.y, offset.z));
    }

    public static VoxelShape placedShape(LanternBlock.Style style, BlockState state, Vec3d offset, int cellY) {
        return DecorShapeCells.part(placedWhole(style, state, offset), 0, cellY, 0);
    }

    public static VoxelShape chain(LanternBlock.Size size, boolean canopy) {
        return CHAIN[size.ordinal()][canopy ? 1 : 0];
    }
}
