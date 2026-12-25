package com.oliver.daedalon.block;

import com.google.gson.JsonParser;
import net.minecraft.block.BlockState;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Saved mounting data keeps the model, interaction shape and copied preview in agreement. */
public final class FinialSupport {
    private FinialSupport() { }
    public static final String TEMPLATE = "/assets/daedalon/authoring_models/block/finial/support_base.json";
    public static final double COPING_THICKNESS = 3.6 / 16.0;
    public static final double GRAND_COPING_THICKNESS = 8.0 / 16.0;
    private static final double[] BASE_DIMENSIONS = baseDimensions();
    public static final double BASE_THICKNESS = BASE_DIMENSIONS[1];
    public static final double BASE_WIDTH = BASE_DIMENSIONS[0];
    private static final int SLOPE_SLICES = 16;
    private static final int ROTATED_BASE_ROWS = 8;
    private static final double AXIS_EPSILON = 1.0e-8;

    public enum Profile implements StringIdentifiable {
        NONE("none",0,1,0,0,false),
        SLOPE("slope",0,1,0,-1,false),
        SHALLOW_LOWER("shallow_lower",0,1,-.5,-1,false),
        SHALLOW_UPPER("shallow_upper",0,1,0,-.5,false),
        STEEP_LOWER("steep_lower",0,.5,0,-1,false),
        STEEP_UPPER("steep_upper",.5,1,0,-1,false),
        STEEP_UPPER_OFFSET("steep_upper_offset",.5,1,0,-1,false,true),
        DIAGONAL("diagonal",Alignment.DIAGONAL,false),
        SHALLOW_BROAD_RIGHT("shallow_broad_right",Alignment.SHALLOW_BROAD_RIGHT,false),
        SHALLOW_BROAD_LEFT("shallow_broad_left",Alignment.SHALLOW_BROAD_LEFT,false),
        SHALLOW_BROAD_WIDE_RIGHT("shallow_broad_wide_right",Alignment.SHALLOW_BROAD_WIDE_RIGHT,false),
        SHALLOW_BROAD_WIDE_LEFT("shallow_broad_wide_left",Alignment.SHALLOW_BROAD_WIDE_LEFT,false),
        SHALLOW_NARROW_RIGHT("shallow_narrow_right",Alignment.SHALLOW_NARROW_RIGHT,false),
        SHALLOW_NARROW_LEFT("shallow_narrow_left",Alignment.SHALLOW_NARROW_LEFT,false),
        SHALLOW_NARROW_THIN_RIGHT("shallow_narrow_thin_right",Alignment.SHALLOW_NARROW_THIN_RIGHT,false),
        SHALLOW_NARROW_THIN_LEFT("shallow_narrow_thin_left",Alignment.SHALLOW_NARROW_THIN_LEFT,false),
        COPING_FLAT("coping_flat",0,1,0,0,true),
        COPING_SLOPE("coping_slope",0,1,0,-1,true),
        COPING_SHALLOW_LOWER("coping_shallow_lower",0,1,-.5,-1,true),
        COPING_SHALLOW_UPPER("coping_shallow_upper",0,1,0,-.5,true),
        COPING_STEEP_LOWER("coping_steep_lower",0,.5,0,-1,true),
        COPING_STEEP_UPPER("coping_steep_upper",.5,1,0,-1,true),
        COPING_STEEP_UPPER_OFFSET("coping_steep_upper_offset",.5,1,0,-1,true,true),
        COPING_DIAGONAL("coping_diagonal",Alignment.DIAGONAL),
        COPING_SHALLOW_BROAD_RIGHT("coping_shallow_broad_right",Alignment.SHALLOW_BROAD_RIGHT),
        COPING_SHALLOW_BROAD_LEFT("coping_shallow_broad_left",Alignment.SHALLOW_BROAD_LEFT),
        COPING_SHALLOW_BROAD_WIDE_RIGHT("coping_shallow_broad_wide_right",Alignment.SHALLOW_BROAD_WIDE_RIGHT),
        COPING_SHALLOW_BROAD_WIDE_LEFT("coping_shallow_broad_wide_left",Alignment.SHALLOW_BROAD_WIDE_LEFT),
        COPING_SHALLOW_NARROW_RIGHT("coping_shallow_narrow_right",Alignment.SHALLOW_NARROW_RIGHT),
        COPING_SHALLOW_NARROW_LEFT("coping_shallow_narrow_left",Alignment.SHALLOW_NARROW_LEFT),
        COPING_SHALLOW_NARROW_THIN_RIGHT("coping_shallow_narrow_thin_right",Alignment.SHALLOW_NARROW_THIN_RIGHT),
        COPING_SHALLOW_NARROW_THIN_LEFT("coping_shallow_narrow_thin_left",Alignment.SHALLOW_NARROW_THIN_LEFT),
        COPING_FLAT_HALF("coping_flat_half",0,1,-.5,-.5,true),
        HALF_HEIGHT("half_height",0,1,-.5,-.5,false),
        COPING_GRAND_FLAT("coping_grand_flat",0,1,0,0,GRAND_COPING_THICKNESS),
        COPING_GRAND_SLOPE("coping_grand_slope",0,1,0,-1,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_LOWER("coping_grand_shallow_lower",0,1,-.5,-1,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_UPPER("coping_grand_shallow_upper",0,1,0,-.5,GRAND_COPING_THICKNESS),
        COPING_GRAND_STEEP_LOWER("coping_grand_steep_lower",0,.5,0,-1,GRAND_COPING_THICKNESS),
        COPING_GRAND_STEEP_UPPER("coping_grand_steep_upper",.5,1,0,-1,GRAND_COPING_THICKNESS),
        COPING_GRAND_STEEP_UPPER_OFFSET("coping_grand_steep_upper_offset",.5,1,0,-1,GRAND_COPING_THICKNESS,true),
        COPING_GRAND_DIAGONAL("coping_grand_diagonal",Alignment.DIAGONAL,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_BROAD_RIGHT("coping_grand_shallow_broad_right",Alignment.SHALLOW_BROAD_RIGHT,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_BROAD_LEFT("coping_grand_shallow_broad_left",Alignment.SHALLOW_BROAD_LEFT,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_BROAD_WIDE_RIGHT("coping_grand_shallow_broad_wide_right",Alignment.SHALLOW_BROAD_WIDE_RIGHT,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_BROAD_WIDE_LEFT("coping_grand_shallow_broad_wide_left",Alignment.SHALLOW_BROAD_WIDE_LEFT,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_NARROW_RIGHT("coping_grand_shallow_narrow_right",Alignment.SHALLOW_NARROW_RIGHT,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_NARROW_LEFT("coping_grand_shallow_narrow_left",Alignment.SHALLOW_NARROW_LEFT,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_NARROW_THIN_RIGHT("coping_grand_shallow_narrow_thin_right",Alignment.SHALLOW_NARROW_THIN_RIGHT,GRAND_COPING_THICKNESS),
        COPING_GRAND_SHALLOW_NARROW_THIN_LEFT("coping_grand_shallow_narrow_thin_left",Alignment.SHALLOW_NARROW_THIN_LEFT,GRAND_COPING_THICKNESS),
        COPING_GRAND_FLAT_HALF("coping_grand_flat_half",0,1,-.5,-.5,GRAND_COPING_THICKNESS);

        public final double start,end,high,low;
        public final boolean coping;
        public final boolean offset;
        public final double copingThickness;
        public final Alignment alignment;
        private final String name;
        Profile(String name,double start,double end,double high,double low,boolean coping) {
            this(name,start,end,high,low,coping ? COPING_THICKNESS : 0,false);
        }
        Profile(String name,double start,double end,double high,double low,boolean coping,boolean offset) {
            this(name,start,end,high,low,coping ? COPING_THICKNESS : 0,offset);
        }
        Profile(String name,double start,double end,double high,double low,double thickness) {
            this(name,start,end,high,low,thickness,false);
        }
        Profile(String name,double start,double end,double high,double low,double thickness,boolean offset) {
            this.name=name; this.start=start; this.end=end; this.high=high; this.low=low; this.coping=thickness>0;
            this.copingThickness=thickness;
            this.alignment=Alignment.AXIS; this.offset=offset;
        }
        Profile(String name,Alignment alignment) {
            this(name,alignment,true);
        }
        Profile(String name,Alignment alignment,boolean coping) {
            this(name,alignment,coping ? COPING_THICKNESS : 0);
        }
        Profile(String name,Alignment alignment,double thickness) {
            this.name=name; this.start=0; this.end=1; this.high=0; this.low=0; this.coping=thickness>0;
            this.copingThickness=thickness; this.alignment=alignment; this.offset=false;
        }
        private static final java.util.Map<String,Profile> BY_NAME=byName();
        private static java.util.Map<String,Profile> byName() {
            var result=new java.util.HashMap<String,Profile>();
            for(Profile value:values()) result.put(value.name,value);
            return java.util.Map.copyOf(result);
        }
        @Override public String asString() { return name; }
        public double gradient() { return (high-low)/(end-start); }
        public double height(double x) { return high-(x-start)*gradient(); }
        public static Profile find(String surface,boolean coping) {
            return find(surface,coping,false);
        }
        public static Profile find(String surface,boolean coping,boolean grand) {
            return BY_NAME.getOrDefault((coping ? grand ? "coping_grand_" : "coping_" : "")+surface,NONE);
        }
        public boolean grand() { return copingThickness==GRAND_COPING_THICKNESS; }
        public Profile reflected() {
            return alignment==Alignment.AXIS || alignment==Alignment.DIAGONAL ? this
                    : find(alignment.name.replace("right","temporary").replace("left","right").replace("temporary","left"),coping,grand());
        }
    }

    public enum Alignment implements StringIdentifiable {
        AXIS("axis",0,0,0),
        DIAGONAL("diagonal",-Math.PI/4,-.25,-.25),
        SHALLOW_BROAD_RIGHT("shallow_broad_right",-Math.atan(2),-.2,-.1),
        SHALLOW_BROAD_LEFT("shallow_broad_left",Math.atan(2),-.2,.1),
        SHALLOW_BROAD_WIDE_RIGHT("shallow_broad_wide_right",-Math.atan(2),-.4,-.2),
        SHALLOW_BROAD_WIDE_LEFT("shallow_broad_wide_left",Math.atan(2),-.4,.2),
        SHALLOW_NARROW_RIGHT("shallow_narrow_right",-Math.atan(2),-.65,-.2),
        SHALLOW_NARROW_LEFT("shallow_narrow_left",Math.atan(2),-.65,.2),
        SHALLOW_NARROW_THIN_RIGHT("shallow_narrow_thin_right",-Math.atan(2),-.45,-.1),
        SHALLOW_NARROW_THIN_LEFT("shallow_narrow_thin_left",Math.atan(2),-.45,.1);
        private final String name;
        public final double yaw,offsetX,offsetZ;
        Alignment(String name,double yaw,double offsetX,double offsetZ) {
            this.name=name; this.yaw=yaw; this.offsetX=offsetX; this.offsetZ=offsetZ;
        }
        @Override public String asString() { return name; }
        public static Alignment find(String name) {
            for(Alignment value:values()) if(value.name.equals(name)) return value;
            return AXIS;
        }
    }

    public record Fit(double centreX,double centreZ,double planeY,double gradientX,double gradientZ,
                      double yaw,double baseWidth,double bodyY,boolean mounted) {
        public double bottom(double x,double z) {
            return planeY+gradientX*(x-centreX)+gradientZ*(z-centreZ);
        }
        public double x(double localX,double localZ) {
            return centreX+localX*Math.cos(yaw)-localZ*Math.sin(yaw);
        }
        public double z(double localX,double localZ) {
            return centreZ+localX*Math.sin(yaw)+localZ*Math.cos(yaw);
        }
    }

    private record Key(FixedDecorBlock.Style style,TwoSizeDecorBlock.Size size,Profile profile,Direction facing) { }
    private static final java.util.Map<Key,Fit> FITS=new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<Key,VoxelShape> SHAPES=new java.util.concurrent.ConcurrentHashMap<>();
    private static Key key(BlockState state,FixedDecorBlock.Style style) {
        Profile profile=state.get(FinialBlock.SUPPORT);
        return new Key(style,state.get(TwoSizeDecorBlock.SIZE),profile,
                profile==Profile.NONE || profile==Profile.HALF_HEIGHT ? Direction.EAST : state.get(FinialBlock.FACING));
    }
    public static Fit fit(BlockState state,FixedDecorBlock.Style style) {
        return FITS.computeIfAbsent(key(state,style),FinialSupport::createFit);
    }
    private static Fit createFit(Key key) {
        Profile profile=key.profile();
        double scale=key.size()==TwoSizeDecorBlock.Size.SMALL ? 1 : 2;
        if(profile==Profile.NONE) return new Fit(.5,.5,0,0,0,0,0,0,false);
        if(profile==Profile.HALF_HEIGHT) return new Fit(.5,.5,-.5,0,0,0,0,-.5,false);
        Direction facing=key.facing();
        double angle=quarterAngle(facing),cos=Math.cos(angle),sin=Math.sin(angle);
        Alignment alignment=profile.alignment;
        double normalLength=Math.sqrt(1+profile.gradient()*profile.gradient());
        double thickness=profile.copingThickness;
        // Full-width caps keep the ornament over the block centre. A steep half-width
        // cap's finite top deck is shifted by its normal extrusion, so retain that deck centre.
        double nativeX=(profile.start+profile.end)*.5;
        if(profile.end-profile.start<1) nativeX+=profile.gradient()*thickness/normalLength;
        double nativeZ=.5;
        if(alignment!=Alignment.AXIS) { nativeX=.5+alignment.offsetX; nativeZ=.5+alignment.offsetZ; }
        double x=.5+(nativeX-.5)*cos-(nativeZ-.5)*sin;
        double z=.5+(nativeX-.5)*sin+(nativeZ-.5)*cos;
        if(profile.offset) {
            x-=facing.getOffsetX(); z-=facing.getOffsetZ();
        }
        // Evaluate the same authored top plane at the chosen horizontal anchor.
        double planeY=profile.height(nativeX)+thickness*normalLength-(profile.coping ? 1 : 0);
        double gradientX=-profile.gradient()*cos,gradientZ=-profile.gradient()*sin;
        double yaw=angle+alignment.yaw;
        double width=(key.style().finialFootWidth()+1.0/16.0)*scale*BASE_WIDTH;
        double projectedGradient=Math.abs(gradientX*Math.cos(yaw)+gradientZ*Math.sin(yaw))
                +Math.abs(-gradientX*Math.sin(yaw)+gradientZ*Math.cos(yaw));
        return new Fit(x,z,planeY,gradientX,gradientZ,yaw,width,
                planeY+projectedGradient*width*.5+BASE_THICKNESS*scale,true);
    }

    public static VoxelShape shape(BlockState state,FixedDecorBlock.Style style) {
        return SHAPES.computeIfAbsent(key(state,style),FinialSupport::createShape);
    }
    private static VoxelShape createShape(Key key) {
        Fit fit=FITS.computeIfAbsent(key,FinialSupport::createFit);
        double bodyScale = key.size()==TwoSizeDecorBlock.Size.SMALL ? .5 : 1;
        String mesh = key.style().resourceStem();
        double yaw = fit.yaw();
        Alignment alignment = key.profile().alignment;
        if (alignment != Alignment.AXIS && alignment != Alignment.DIAGONAL) {
            mesh += alignment.yaw > 0 ? "_shallow_left" : "_shallow_right";
            yaw -= alignment.yaw;
        }
        int turns = (int)Math.round(yaw / (Math.PI / 4));
        VoxelShape result = MeshVoxelShapes.pose(mesh, turns, bodyScale, bodyScale, bodyScale,
                fit.centreX(), fit.bodyY(), fit.centreZ());
        if (fit.mounted()) {
            for (Box box : fittedBaseBoxes(fit)) {
                result = VoxelShapes.combine(result, VoxelShapes.cuboid(box), BooleanBiFunction.OR);
            }
        }
        return result;
    }

    private static List<Box> fittedBaseBoxes(Fit fit) {
        double half = fit.baseWidth() * .5;
        double c = Math.cos(fit.yaw());
        double s = Math.sin(fit.yaw());
        if (Math.abs(fit.gradientX()) > AXIS_EPSILON || Math.abs(fit.gradientZ()) > AXIS_EPSILON) {
            return slopeBaseBoxes(fit, half);
        }
        if (Math.abs(c * s) < AXIS_EPSILON) {
            return List.of(new Box(fit.centreX() - half, fit.planeY(), fit.centreZ() - half,
                    fit.centreX() + half, fit.bodyY(), fit.centreZ() + half));
        }

        // Rotated supports have a flat underside. One continuous strip covers each row of their convex footprint.
        List<Box> boxes = new ArrayList<>(ROTATED_BASE_ROWS);
        double reach = (Math.abs(c) + Math.abs(s)) * half;
        double step = 2 * reach / ROTATED_BASE_ROWS;
        double padding = (Math.abs(c) + Math.abs(s)) * step * .5;
        for (int z = 0; z < ROTATED_BASE_ROWS; z++) {
            double dz = (z + .5) * step - reach;
            int first = ROTATED_BASE_ROWS;
            int last = -1;
            for (int x = 0; x < ROTATED_BASE_ROWS; x++) {
                double dx = (x + .5) * step - reach;
                if (Math.abs(dx * c + dz * s) >= half + padding - AXIS_EPSILON
                        || Math.abs(-dx * s + dz * c) >= half + padding - AXIS_EPSILON) continue;
                first = Math.min(first, x);
                last = x;
            }
            if (last >= first) boxes.add(new Box(
                    fit.centreX() - reach + first * step, fit.planeY(), fit.centreZ() - reach + z * step,
                    fit.centreX() - reach + (last + 1) * step, fit.bodyY(), fit.centreZ() - reach + (z + 1) * step));
        }
        return boxes;
    }

    private static List<Box> slopeBaseBoxes(Fit fit, double half) {
        // Sloped supports run along one world axis. Use each strip's downhill edge to keep contact with its plane.
        List<Box> boxes = new ArrayList<>(SLOPE_SLICES);
        boolean alongX = Math.abs(fit.gradientX()) > AXIS_EPSILON;
        double gradient = alongX ? fit.gradientX() : fit.gradientZ();
        double step = 2 * half / SLOPE_SLICES;
        for (int i = 0; i < SLOPE_SLICES; i++) {
            double start = -half + i * step;
            double end = -half + (i + 1) * step;
            double bottom = fit.planeY() + gradient * (gradient < 0 ? end : start);
            boxes.add(new Box(
                    fit.centreX() + (alongX ? start : -half), bottom, fit.centreZ() + (alongX ? -half : start),
                    fit.centreX() + (alongX ? end : half), fit.bodyY(), fit.centreZ() + (alongX ? half : end)));
        }
        return boxes;
    }

    public static double quarterAngle(Direction facing) {
        return switch(facing) {
            case EAST -> 0; case SOUTH -> Math.PI/2; case WEST -> Math.PI; case NORTH -> -Math.PI/2;
            default -> throw new IllegalArgumentException("Finial facing must be horizontal");
        };
    }

    private static double[] baseDimensions() {
        try(var input=FinialSupport.class.getResourceAsStream(TEMPLATE)) {
            if(input==null) throw new IllegalStateException("Missing editable finial base "+TEMPLATE);
            var json=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();
            if(json.getAsJsonArray("elements").size()!=1) throw new IllegalStateException("Finial support template must contain one square cuboid");
            var element=json.getAsJsonArray("elements").get(0).getAsJsonObject();
            double width=(element.getAsJsonArray("to").get(0).getAsDouble()-element.getAsJsonArray("from").get(0).getAsDouble())/16;
            double depth=(element.getAsJsonArray("to").get(2).getAsDouble()-element.getAsJsonArray("from").get(2).getAsDouble())/16;
            double height=(element.getAsJsonArray("to").get(1).getAsDouble()-element.getAsJsonArray("from").get(1).getAsDouble())/16;
            if(!Double.isFinite(height) || height<=0 || height>.25) throw new IllegalStateException("Finial base height must be 0..4 model units");
            if(!Double.isFinite(width) || width<=0 || width>2 || Math.abs(width-depth)>.00001)
                throw new IllegalStateException("Finial base must have a square footprint of 0..32 model units");
            return new double[]{width,height,depth};
        } catch(java.io.IOException exception) { throw new IllegalStateException("Cannot read editable finial base",exception); }
    }
}
