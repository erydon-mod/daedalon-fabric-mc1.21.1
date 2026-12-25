package com.oliver.daedalon.glaux;

import com.oliver.daedalon.block.MeshVoxelShapes;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

/** Shared server collision uses the authored neutral head. Its client-only pose is different for each viewer. */
public final class GlauxShape {
    private static final VoxelShape[][] SHAPES = create();
    private static final Box[] BOUNDS = new Box[4];

    static {
        for (Direction facing : Direction.Type.HORIZONTAL) {
            BOUNDS[facing.getHorizontal()] = get(false, facing).getBoundingBox()
                    .union(get(true, facing).getBoundingBox().offset(0, 1, 0));
        }
    }

    public static Box bounds(Direction facing) {
        return BOUNDS[facing.getHorizontal()];
    }

    private GlauxShape() {}

    public static VoxelShape get(boolean upper, Direction facing) {
        return SHAPES[upper ? 1 : 0][facing.getHorizontal()];
    }

    private static VoxelShape[][] create() {
        VoxelShape[][] shapes = new VoxelShape[2][4];
        for (Direction facing : Direction.Type.HORIZONTAL) {
            int turns = facing.getHorizontal() * 2;
            shapes[0][facing.getHorizontal()] = posed("glaux_body_lower", turns);
            shapes[1][facing.getHorizontal()] = VoxelShapes.combine(posed("glaux_body_upper", turns),
                    posed("glaux_head_near", turns), BooleanBiFunction.OR);
        }
        return shapes;
    }

    private static VoxelShape posed(String mesh, int turns) {
        return MeshVoxelShapes.pose(mesh, turns, 1, 1, 1, .5, 0, .5);
    }
}
