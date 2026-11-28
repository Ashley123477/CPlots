package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Environmental changes have no tenant identity: use the effective base rules at the changed cell. */
public final class PlotEnvironmentRules {
    private PlotEnvironmentRules() { }
    public static boolean allows(Level level, BlockPos pos, int rule) {
        return level.isClientSide || !RegionHelper.handleEventCancellation(null, level, null, new Location(level, pos), rule);
    }
}
