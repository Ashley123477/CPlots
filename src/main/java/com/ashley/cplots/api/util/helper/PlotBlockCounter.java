package com.ashley.cplots.api.util.helper;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** Fresh section-palette counts: no stale cache after explosions, pistons or other mods' edits. */
public final class PlotBlockCounter {
    private static final long MAX_SECTIONS = 8192;

    private PlotBlockCounter() {}

    public static long volume(AABB box) {
        return Math.multiplyExact(Math.multiplyExact((long) box.getXsize(), (long) box.getYsize()), (long) box.getZsize());
    }

    /** Counts the current post-placement state, stopping once the limit is exceeded. Never loads chunks. */
    public static long count(ServerLevel level, AABB box, Block block, long limit) {
        if (box.getXsize() == 0 || box.getYsize() == 0 || box.getZsize() == 0) return 0;
        int minX = (int) box.minX, maxX = (int) box.maxX - 1;
        int minY = Math.max((int) box.minY, level.getMinBuildHeight());
        int maxY = Math.min((int) box.maxY, level.getMaxBuildHeight()) - 1;
        int minZ = (int) box.minZ, maxZ = (int) box.maxZ - 1;
        if (minY > maxY) return 0;
        long sections = Math.multiplyExact(Math.multiplyExact((long)(maxX >> 4) - (minX >> 4) + 1,
                (long)(maxY >> 4) - (minY >> 4) + 1), (long)(maxZ >> 4) - (minZ >> 4) + 1);
        if (sections > MAX_SECTIONS) throw new IllegalArgumentException("Plot is too large to verify placement limits; ask an operator to reduce its bounds.");

        long total = 0;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) throw new IllegalArgumentException("Load the whole plot before placing a block with a placement limit.");
                int x0 = Math.max(minX, cx << 4), x1 = Math.min(maxX, (cx << 4) + 15);
                int z0 = Math.max(minZ, cz << 4), z1 = Math.min(maxZ, (cz << 4) + 15);
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    var section = chunk.getSection(chunk.getSectionIndex(sy << 4));
                    if (!section.maybeHas(state -> state.is(block))) continue;
                    int y0 = Math.max(minY, sy << 4), y1 = Math.min(maxY, (sy << 4) + 15);
                    if (!section.maybeHas(state -> !state.is(block))) {
                        total += (long)(x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
                    } else if (x1 - x0 == 15 && y1 - y0 == 15 && z1 - z0 == 15) {
                        long[] matches = {0};
                        section.getStates().count((state, count) -> { if (state.is(block)) matches[0] += count; });
                        total += matches[0];
                    } else {
                        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
                            if (section.getBlockState(x & 15, y & 15, z & 15).is(block) && ++total > limit) return total;
                        }
                    }
                    if (total > limit) return total;
                }
            }
        }
        return total;
    }
}
