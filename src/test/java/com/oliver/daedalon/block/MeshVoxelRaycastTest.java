package com.oliver.daedalon.block;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class MeshVoxelRaycastTest {
    @Test void gridTraversalMatchesVanillaBoxHitsFromInsideOutsideAndAcrossCells() {
        Random random=new Random(172410);
        BlockPos origin=new BlockPos(-17,-32,48);
        Vec3d anchor=Vec3d.of(origin);
        for(String name:new String[]{"urn_diota","hedra_3m","artemis_statue","lantern_suspension_half_chain_small"}) {
            VoxelShape mesh=MeshVoxelShapes.shape(name);
            VoxelShape reference=mesh.offset(0,0,0);
            var box=mesh.getBoundingBox();
            var centre=box.getCenter();
            for(int i=0;i<100;i++) {
                Vec3d a=centre.add((random.nextDouble()-.5)*box.getXLength()*2,
                        (random.nextDouble()-.5)*box.getYLength()*2,(random.nextDouble()-.5)*box.getZLength()*2);
                Vec3d b=centre.add((random.nextDouble()-.5)*box.getXLength()*2,
                        (random.nextDouble()-.5)*box.getYLength()*2,(random.nextDouble()-.5)*box.getZLength()*2);
                if(i%4==0)b=new Vec3d(a.x,b.y,a.z);
                if(i<6) {
                    double x = switch(i%3) {case 0 -> box.minX; case 1 -> box.maxX; default -> centre.x;};
                    a=new Vec3d(x,box.maxY+1,centre.z);
                    b=new Vec3d(x,box.minY-1,centre.z);
                    if(i>=3) {Vec3d t=a;a=b;b=t;}
                }
                var wanted=reference.raycast(a.add(anchor),b.add(anchor),origin);
                var actual=mesh.raycast(a.add(anchor),b.add(anchor),origin);
                assertEquals(wanted==null,actual==null,name+" ray "+i);
                if(wanted!=null) {
                    assertEquals(wanted.getSide(),actual.getSide(),name+" face "+i);
                    assertEquals(wanted.isInsideBlock(),actual.isInsideBlock(),name+" inside "+i);
                    assertTrue(wanted.getPos().squaredDistanceTo(actual.getPos())<1e-14,name+" point "+i);
                }
            }
        }
    }
}
