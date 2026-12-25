package com.oliver.daedalon.client.glaux.model;

import java.util.Arrays;
import java.util.List;

/** Atlas-bound immutable vertex buffers, replaced only during resource reload. */
public record GlauxHeadMeshes(List<Part> near,List<Part> middle,List<Part> far,boolean paddedTriangles) {
    public static volatile GlauxHeadMeshes current;
    public GlauxHeadMeshes(List<Part> near,List<Part> middle,List<Part> far) {
        this(near, middle, far, padded(near) && padded(middle) && padded(far));
    }

    // Check the baked cache once per reload. A replacement mesh may contain real quads.
    private static boolean padded(List<Part> parts) {
        for (Part part : parts) {
            float[] data = part.vertices();
            if (data.length % 32 != 0) return false;
            for (int i = 0; i < data.length; i += 32) {
                if (!Arrays.equals(data, i + 16, i + 24, data, i + 24, i + 32)) return false;
            }
        }
        return true;
    }

    public record Part(String name,float[] vertices,int hingeIndex) {
        public Part(String name,float[] vertices){this(name,vertices,name.startsWith("feather_")?Integer.parseInt(name.substring(8)):-1);}
    }
    public List<Part> atDistance(double squaredDistance) {
        return squaredDistance<36?near:squaredDistance<400?middle:far;
    }
}
