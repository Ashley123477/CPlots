package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.main.CPlots;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

/**
 * Create deployers act through a fake player with no plot membership. They may act where an
 * anonymous actor may, or inside the plot that contains the deployer itself (whoever placed it
 * there had build rights). A deployer outside a plot can no longer reach into it.
 */
public final class PlotDeployerRules {
    private PlotDeployerRules() { }
    private static final String DEPLOYER = "com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer";

    public static boolean isDeployer(Player player) {
        return CPlots.isModLoaded("create") && ModCompat.isInstance(player, DEPLOYER);
    }

    public static boolean allows(Player deployer, Location target, int rule) {
        if (!(target.getLevel() instanceof ServerLevel level)) return true;
        RegionProfile profile = RegionHelper.getPrioritizedRegionProfile(target, rule);
        if (profile != null && profile.getType() == RegionProfile.Type.NONE) return false;
        if (!RegionHelper.handleEventCancellation(null, level, null, target, rule)) return true;
        return PlotFluidRules.samePlot(level, origin(deployer), target.getBlockPos());
    }

    /** Create places the fake player 1.5 blocks out along the deployer's facing; step back to the deployer block. */
    static BlockPos origin(Player deployer) {
        return BlockPos.containing(deployer.position().subtract(deployer.getLookAngle().scale(1.5)));
    }
}
