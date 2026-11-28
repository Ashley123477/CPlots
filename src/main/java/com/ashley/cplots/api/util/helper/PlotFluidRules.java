package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.config.CPlotsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** Bounded typed plots form fluid domains independently of their current occupancy. */
public final class PlotFluidRules {
    private PlotFluidRules() { }
    private static RegionProfile plot(ServerLevel level, BlockPos pos) {
        RegionProfile selected = null;
        Vec3 point = Vec3.atCenterOf(pos);
        for (var profile : RegionHelper.allProfiles.values()) {
            if (profile.getLevel() == level && !profile.isGlobal() && profile.getType() != RegionProfile.Type.NONE
                    && profile.getRegion().contains(point) && RegionHelper.precedes(profile, selected)) selected = profile;
        }
        return selected;
    }
    /** Whether both cells belong to the same bounded typed plot (or both to none). */
    public static boolean samePlot(ServerLevel level, BlockPos from, BlockPos to) {
        return plot(level, from) == plot(level, to);
    }
    /** Whether both cells lie in the same bounded typed plot (never true outside plots). */
    public static boolean sameTypedPlot(ServerLevel level, BlockPos from, BlockPos to) {
        RegionProfile plot = plot(level, from);
        return plot != null && plot == plot(level, to);
    }
    public static boolean canFlow(BlockGetter world, BlockPos from, BlockPos to) {
        if (!(world instanceof ServerLevel level) || !CPlotsConfig.COMMON.containPlotFluids.get()) return true;
        return plot(level, from) == plot(level, to);
    }
}
