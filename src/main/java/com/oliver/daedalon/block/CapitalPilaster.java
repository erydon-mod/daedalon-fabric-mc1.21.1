package com.oliver.daedalon.block;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.ArrayVoxelShape;
import net.minecraft.util.shape.BitSetVoxelSet;
import net.minecraft.util.shape.VoxelShape;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class CapitalPilaster {
    private CapitalPilaster() {}
    private static final class Data {
        double[][] triangles;
        @SerializedName("body_foot")
        double bodyFoot;
        double[] heights;
        String[] masks;
        Map<String,Float> fits;
    }
    private static final Data DATA = load();
    public static final double SEAT = DATA.heights[DATA.heights.length - 1];
    /** Keep the top flush while bringing the authored lower rim to the collar. */
    public static final double BODY_SCALE = (1 - SEAT) / (1 - DATA.bodyFoot);
    private static Data load() {
        try (var in = CapitalPilaster.class.getResourceAsStream("/assets/daedalon/geometry/capital_pilaster.json")) {
            if (in == null) throw new IllegalStateException("Missing pilaster data");
            return new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),Data.class);
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }
    static float fit(String style) { return DATA.fits.get(style); }
    private static double[] turn(Direction d,double x,double y,double z) {
        return switch (d) {
            case NORTH -> new double[]{x,y,z};
            case EAST -> new double[]{1-z,y,x};
            case SOUTH -> new double[]{1-x,y,1-z};
            case WEST -> new double[]{z,y,1-x};
            default -> throw new IllegalArgumentException("Vertical mount");
        };
    }
    public interface Triangle { void accept(double[] a,double[] b,double[] c); }
    /** Called only when building the shared directional mesh. No backing arrays escape. */
    public static void triangles(Direction d,Triangle sink) {
        for (double[] r : DATA.triangles) sink.accept(turn(d,r[0],r[1],r[2]),
                turn(d,r[3],r[4],r[5]),turn(d,r[6],r[7],r[8]));
    }
    static VoxelShape neckShape(Direction d,int grid) {
        var cells = new BitSetVoxelSet(grid, DATA.masks.length, grid);
        for (int y = 0; y < DATA.masks.length; y++) {
            String mask = DATA.masks[y];
            if (mask.length() != grid * grid) throw new IllegalStateException("Wrong neck grid");
            for (int z = 0; z < grid; z++) for (int x = 0; x < grid; x++) {
                if (mask.charAt(z * grid + x) != '1') continue;
                switch (d) {
                    case NORTH -> cells.set(x, y, z);
                    case EAST -> cells.set(grid - 1 - z, y, x);
                    case SOUTH -> cells.set(grid - 1 - x, y, grid - 1 - z);
                    case WEST -> cells.set(z, y, grid - 1 - x);
                    default -> throw new IllegalArgumentException("Vertical mount");
                }
            }
        }
        double[] axis = new double[grid + 1];
        for (int i = 0; i <= grid; i++) axis[i] = (double) i / grid;
        return new Collar(cells, axis);
    }
    private static final class Collar extends ArrayVoxelShape {
        Collar(BitSetVoxelSet cells, double[] horizontal) { super(cells, horizontal, DATA.heights, horizontal); }
    }
    static Box placed(Box b,Direction d,double bottom) {
        b=b.offset(-.5*d.getOffsetX(),0,-.5*d.getOffsetZ());
        return new Box(d==Direction.EAST?0:b.minX,bottom,d==Direction.SOUTH?0:b.minZ,
                d==Direction.WEST?1:b.maxX,b.maxY,d==Direction.NORTH?1:b.maxZ);
    }
}
