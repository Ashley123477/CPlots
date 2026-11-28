package com.ashley.cplots.persistence;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExistingRegionGeometryTest {
    @Test void exactCrashAndEverySignPreserveHalfOpenMembership() {
        BlockPos origin=new BlockPos(-622,101,-612);
        for(int x:new int[]{-6,0,6}) for(int y:new int[]{-1,0,1}) for(int z:new int[]{-7,0,7}) {
            int[] o={-5,2,8},s={x,y,z},p={origin.getX(),origin.getY(),origin.getZ()};
            assertNull(ExistingRegionGeometry.error(origin,new BlockPos(o[0],o[1],o[2]),new BlockPos(x,y,z)));
            AABB legacy=new AABB(p[0]+o[0],p[1]+o[1],p[2]+o[2],p[0]+o[0]+x,p[1]+o[1]+y,p[2]+o[2]+z);
            AABB converted=new AABB(p[0]+o[0]+Math.min(x,0),p[1]+o[1]+Math.min(y,0),p[2]+o[2]+Math.min(z,0),p[0]+o[0]+Math.max(x,0),p[1]+o[1]+Math.max(y,0),p[2]+o[2]+Math.max(z,0));
            assertEquals(legacy,converted);
            for(double a=legacy.minX-1;a<=legacy.maxX+1;a+=0.5)
                for(double b=legacy.minY-1;b<=legacy.maxY+1;b+=0.5)
                    for(double c=legacy.minZ-1;c<=legacy.maxZ+1;c+=0.5)
                        assertEquals(legacy.contains(a,b,c),converted.contains(a,b,c));
        }
        AABB exact=new AABB(-627,103,-604,-621,104,-611);
        assertTrue(exact.contains(-627,103,-611));
        assertFalse(exact.contains(-621,103,-611));
        assertFalse(exact.contains(-627,104,-611));
        assertFalse(exact.contains(-627,103,-604));
    }
    @Test void editingLimitsDoNotInvalidateSavedGeometry() {
        assertNull(ExistingRegionGeometry.error(BlockPos.ZERO,BlockPos.ZERO,new BlockPos(1000,0,-1000)));
        assertNotNull(ExistingRegionGeometry.error(new BlockPos(1,0,0),new BlockPos(Integer.MAX_VALUE,0,0),new BlockPos(1,1,1)));
    }
}
