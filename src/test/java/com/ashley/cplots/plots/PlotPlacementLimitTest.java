package com.ashley.cplots.plots;

import com.ashley.cplots.api.util.helper.PlotBlockCounter;
import com.ashley.cplots.file.PlotBlockPlaceLimitFile.BlockPlaceLimitEntry;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlotPlacementLimitTest {
    @Test void legacyNegativeAxesUseNormalizedVolume() {
        assertEquals(512L, PlotBlockCounter.volume(new AABB(8, 8, 8, 0, 0, 0)));
        assertEquals(512L, PlotBlockCounter.volume(new AABB(0, 0, 0, -8, 8, 8)));
    }
    @Test void volumeBeyondIntegerRangeRemainsPositiveAndExact() {
        assertEquals(1_099_511_627_776L, PlotBlockCounter.volume(new AABB(0, 0, 0, 65536, 256, 65536)));
    }
    @Test void unrepresentableVolumeIsRejected() {
        assertThrows(ArithmeticException.class, () -> PlotBlockCounter.volume(new AABB(0, 0, 0, 2147483648d, 2147483648d, 2147483648d)));
    }
    @Test void emptyCountNeedsNoWorldOrChunkAccess() {
        assertEquals(0L, PlotBlockCounter.count(null, new AABB(0, Integer.MIN_VALUE, 0, 1, Integer.MIN_VALUE, 1), null, 0));
        assertEquals(0L, PlotBlockCounter.count(null, new AABB(0, 0, 0, 0, 1, 1), null, 0));
    }
    @Test void scaledLimitsUseExactRoundingAndLongArithmetic() {
        var entry = new BlockPlaceLimitEntry("minecraft:stone", 10, 4);
        assertEquals(10L, entry.getLimit(1));
        assertEquals(11L, entry.getLimit(2));
        assertEquals(11L, entry.getLimit(5));
        assertEquals(12L, entry.getLimit(6));
        assertEquals(2_147_483_658L, entry.getLimit(8_589_934_592L));
    }
    @Test void fixedAndOverflowingLimitsAreHandled() {
        assertEquals(999L, new BlockPlaceLimitEntry("minecraft:stone", 999, 0).getLimit(Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, new BlockPlaceLimitEntry("minecraft:stone", 999, 1).getLimit(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new BlockPlaceLimitEntry("minecraft:stone", 1, 2).getLimit(-1));
    }
}
