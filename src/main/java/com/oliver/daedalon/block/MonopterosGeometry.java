package com.oliver.daedalon.block;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import java.util.ArrayList;
import net.minecraft.util.shape.ArrayVoxelShape;
import net.minecraft.util.shape.BitSetVoxelSet;
import java.util.List;

/** Fixed shell cells, shared by all finishes; no world scans or mesh work at query time. */
final class MonopterosGeometry {
    static final int RADIUS = 4;
    static final int HEIGHT_CELLS = 6;
    private static final VoxelShape[][] PARTS = new VoxelShape[3][9*9*HEIGHT_CELLS];
    private static final List<List<BlockPos>> OFFSETS = new ArrayList<>();

    static {
        for (MonopterosBlock.Diameter size : MonopterosBlock.Diameter.values()) {
            VoxelShape[] parts = PARTS[size.ordinal()];
            List<BlockPos> offsets = new ArrayList<>();
            VoxelShape whole = shell(size);
            for (int y = 0; y < HEIGHT_CELLS; y++) for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int x = -RADIUS; x <= RADIUS; x++) {
                    VoxelShape local = DecorShapeCells.part(whole, x, y, z);
                    parts[index(x, y, z)] = local;
                    if (!local.isEmpty() && (x | y | z) != 0) offsets.add(new BlockPos(x, y, z));
                }
            }
            OFFSETS.add(List.copyOf(offsets));
        }
    }

    /** Sample each measured radial band separately so the empty interior stays accessible. */
    private static VoxelShape shell(MonopterosBlock.Diameter size) {
        int width = size.metres * 8;
        int bands = MonopterosProfile.RADII.length;
        var occupied = new BitSetVoxelSet(width, bands, width);
        double[] horizontal = new double[width + 1], vertical = new double[bands + 1];
        for (int i = 0; i <= width; i++) horizontal[i] = .5 - size.metres * .5 + i / 8.0;
        for (int i = 0; i <= bands; i++) vertical[i] = (double) size.height * i / bands;
        for (int x = 0; x < width; x++) for (int z = 0; z < width; z++) {
            double x0 = horizontal[x] - .5, x1 = horizontal[x+1] - .5;
            double z0 = horizontal[z] - .5, z1 = horizontal[z+1] - .5;
            double nearX = Math.max(0, Math.max(x0, -x1)), nearZ = Math.max(0, Math.max(z0, -z1));
            double farX = Math.max(Math.abs(x0), Math.abs(x1)), farZ = Math.max(Math.abs(z0), Math.abs(z1));
            double near = Math.hypot(nearX, nearZ), far = Math.hypot(farX, farZ);
            for (int y = 0; y < bands; y++) {
                double[] radii = MonopterosProfile.RADII[y];
                if (near <= radii[1] * size.metres && far >= radii[0] * size.metres) occupied.set(x, y, z);
            }
        }
        return new Shell(occupied, horizontal, vertical);
    }

    private static final class Shell extends ArrayVoxelShape {
        Shell(BitSetVoxelSet cells, double[] horizontal, double[] vertical) { super(cells, horizontal, vertical, horizontal); }
    }

    private MonopterosGeometry() {}
    static int index(int x,int y,int z) { return (y*9+z+RADIUS)*9+x+RADIUS; }
    static VoxelShape part(MonopterosBlock.Diameter size,int x,int y,int z) {
        return PARTS[size.ordinal()][index(x,y,z)];
    }
    static List<BlockPos> offsets(MonopterosBlock.Diameter size) { return OFFSETS.get(size.ordinal()); }
}
