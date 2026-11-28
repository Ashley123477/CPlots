package com.ashley.cplots.persistence;

import net.minecraft.core.BlockPos;

/** Persisted AABBs have a different contract from administrator editing limits.
 * Legacy AABB sorts endpoints and contains [min,max); zero axes are empty.
 * Global protection bypasses that AABB, including when its axes are zero.
 */
public final class ExistingRegionGeometry {
    private ExistingRegionGeometry() {}

    public static String error(BlockPos origin, BlockPos offset, BlockPos size) {
        if (origin == null || offset == null || size == null) return "missing geometry";
        int[] p={origin.getX(),origin.getY(),origin.getZ()};
        int[] o={offset.getX(),offset.getY(),offset.getZ()};
        int[] s={size.getX(),size.getY(),size.getZ()};
        for (int i=0;i<3;i++) {
            long start=(long)p[i]+o[i], end=start+s[i];
            if (start<Integer.MIN_VALUE || start>Integer.MAX_VALUE || end<Integer.MIN_VALUE || end>Integer.MAX_VALUE)
                return "legacy endpoint integer overflow on axis "+"XYZ".charAt(i);
        }
        return null;
    }
}
