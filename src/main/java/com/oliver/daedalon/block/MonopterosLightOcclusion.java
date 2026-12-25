package com.oliver.daedalon.block;

import com.oliver.daedalon.block.MonopterosBlock.Diameter;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Direction;

/** Block-light barriers for the links between Minecraft's block-sized light samples. */
public final class MonopterosLightOcclusion {
    private static final Diameter[] DIAMETERS = Diameter.values();
    private static final int RADIUS = MonopterosGeometry.RADIUS;
    private static final int WIDTH = 2 * RADIUS + 1;

    private MonopterosLightOcclusion() { }

    public static boolean canOcclude(BlockState state) {
        return mask(state) != 0;
    }

    public static boolean blocksFace(BlockState state, Direction direction) {
        return (mask(state) & bit(direction)) != 0;
    }

    /** Coordinates are model-local, with the centre of the base at (.5, 0, .5). */
    public static boolean inside(Diameter diameter, double x, double y, double z) {
        if (y < 0 || y >= diameter.height) return false;
        double[][] radii = MonopterosProfile.RADII;
        double radius = radii[(int) (y * radii.length / diameter.height)][0] * diameter.metres;
        double dx = x - 0.5;
        double dz = z - 0.5;
        return dx * dx + dz * dz < radius * radius;
    }

    private static int mask(BlockState state) {
        if (state.getBlock() instanceof MonopterosPartBlock) {
            int profile = state.get(MonopterosPartBlock.LIGHT_PROFILE);
            if (profile == 0) return 0; // A saved helper awaits its owner's diameter.
            return Masks.BY_DIAMETER[profile - 1][MonopterosGeometry.index(
                    state.get(MonopterosPartBlock.X) - RADIUS, state.get(MonopterosPartBlock.Y),
                    state.get(MonopterosPartBlock.Z) - RADIUS)];
        }
        if (state.getBlock() instanceof MonopterosBlock) {
            return Masks.BY_DIAMETER[state.get(MonopterosBlock.DIAMETER).ordinal()][MonopterosGeometry.index(0, 0, 0)];
        }
        return 0;
    }

    private static int bit(Direction direction) {
        return 1 << direction.ordinal();
    }

    private static final class Masks {
        private static final byte[][] BY_DIAMETER = create();

        private static byte[][] create() {
            byte[][] masks = new byte[DIAMETERS.length][WIDTH * WIDTH * MonopterosGeometry.HEIGHT_CELLS];
            for (Diameter diameter : DIAMETERS) {
                byte[] cells = masks[diameter.ordinal()];
                for (int y = 0; y < MonopterosGeometry.HEIGHT_CELLS; y++) {
                    for (int z = -RADIUS; z <= RADIUS; z++) {
                        for (int x = -RADIUS; x <= RADIUS; x++) {
                            if ((x | y | z) != 0 && MonopterosGeometry.part(diameter, x, y, z).isEmpty()) continue;
                            cells[MonopterosGeometry.index(x, y, z)] = faces(diameter, x, y, z);
                        }
                    }
                }
            }
            return masks;
        }

        private static byte faces(Diameter diameter, int x, int y, int z) {
            boolean inside = inside(diameter, x + 0.5, y + 0.5, z + 0.5);
            int mask = 0;
            for (Direction direction : Direction.values()) {
                int adjacentY = y + direction.getOffsetY();
                if (adjacentY < 0) continue; // The opening below the rim passes light.
                boolean adjacentInside = inside(diameter, x + direction.getOffsetX() + 0.5,
                        adjacentY + 0.5, z + direction.getOffsetZ() + 0.5);
                if (inside != adjacentInside) mask |= bit(direction);
            }
            return (byte) mask;
        }
    }
}
