package com.oliver.daedalon.block;

import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PlinthCollisionShapeTest {
    private static final double EPSILON = 1.0E-7;
    private static final int MAX_BOXES = 50;

    @Test
    void placedPlinthShapesStayWithinBudgetAndKeepTheirBearingSurfaces() {
        for (PlinthBlock.Style style : PlinthBlock.Style.values()) {
            for (PlinthBlock.Size size : PlinthBlock.Size.values()) {
                for (Direction facing : Direction.Type.HORIZONTAL) {
                    checkPlacedShape(style, size, facing, false);
                    checkPlacedShape(style, size, facing, true);
                }
            }
        }
    }

    @Test
    void fountainPartsRetainThePlinthShapeAtTheBasinFloor() {
        for (PlinthBlock.Style style : PlinthBlock.Style.values()) {
            for (PlinthBlock.Size size : PlinthBlock.Size.values()) {
                VoxelShape standalone = placedShape(style, size, Direction.NORTH, .5, 0, .5);
                double floor = FountainBasinBlock.Style.GREEK.basinFloorY(FountainBasinBlock.Size.LARGE);
                checkFountainParts(standalone, floor, style, size);
                checkFountainParts(standalone, 1 + floor, style, size);
            }
        }
    }

    private static void checkPlacedShape(PlinthBlock.Style style, PlinthBlock.Size size,
                                         Direction facing, boolean offset) {
        String pose = style + " " + size + " " + facing + " offset=" + offset;
        double distance = offset ? DecorShapeTransforms.OFFSET_DISTANCE : 0;
        double x = .5 + facing.getOffsetX() * distance;
        double y = offset ? DecorShapeTransforms.OFFSET_BASE_Y : 0;
        double z = .5 + facing.getOffsetZ() * distance;
        double height = size.height();
        VoxelShape shape = placedShape(style, size, facing, x, y, z);
        int boxes = shape.getBoundingBoxes().size();
        assertTrue(boxes > 0 && boxes <= MAX_BOXES, () -> pose + " uses " + boxes + " boxes");

        Vec3d middle = new Vec3d(x, y + height / 2, z);
        Vec3d bottom = hit(shape, new Vec3d(x, y - .1, z), middle);
        Vec3d top = hit(shape, new Vec3d(x, y + height + .1, z), middle);
        assertEquals(y, bottom.y, EPSILON, pose);
        assertEquals(y + height, top.y, EPSILON, pose);

        Vec3d base = new Vec3d(x, y + height * .05, z);
        double baseSide = hit(shape, base.add(2, 0, 0), base).x;
        double shaftSide = hit(shape, middle.add(2, 0, 0), middle).x;
        assertTrue(baseSide - shaftSide > size.renderScale() / 16, () -> pose + " lost its inset shaft");
    }

    private static VoxelShape placedShape(PlinthBlock.Style style, PlinthBlock.Size size, Direction facing,
                                          double x, double y, double z) {
        double scale = size.renderScale();
        int turns = Math.floorMod(facing.getHorizontal() - Direction.NORTH.getHorizontal(), 4) * 2;
        return MeshVoxelShapes.pose(style.resourceStem(), turns, scale, scale, scale, x, y, z);
    }

    private static Vec3d hit(VoxelShape shape, Vec3d start, Vec3d end) {
        var hit = shape.raycast(start, end, BlockPos.ORIGIN);
        assertNotNull(hit, () -> "Plinth missed a bearing or shaft ray from " + start + " to " + end);
        return hit.getPos();
    }

    private static void checkFountainParts(VoxelShape standalone, double baseY,
                                           PlinthBlock.Style style, PlinthBlock.Size size) {
        VoxelShape attached = standalone.offset(0, baseY, 0);
        VoxelShape[] parts = new VoxelShape[FountainBasinGeometry.PART_SHAPE_COUNT];
        Arrays.fill(parts, VoxelShapes.empty());
        FountainAssemblyLayout.mergeIntoParts(parts, attached);
        VoxelShape combined = VoxelShapes.empty();
        int radius = FountainBasinGeometry.PART_RADIUS;
        for (int y = 0; y <= FountainBasinGeometry.MAX_PART_Y; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    VoxelShape part = parts[FountainBasinGeometry.partIndex(x, y, z)];
                    if (!part.isEmpty()) {
                        combined = VoxelShapes.combine(combined, part.offset(x, y, z), BooleanBiFunction.OR);
                    }
                }
            }
        }
        assertFalse(VoxelShapes.matchesAnywhere(attached, combined, BooleanBiFunction.NOT_SAME),
                () -> style + " " + size + " changed after attaching at Y=" + baseY);
    }
}
