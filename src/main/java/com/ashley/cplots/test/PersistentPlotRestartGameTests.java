package com.ashley.cplots.test;

import com.ashley.cplots.persistence.*;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.helper.RegionHelper;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cplots_ledger_restart") @PrefixGameTestTemplate(false)
public final class PersistentPlotRestartGameTests {
    @GameTest(templateNamespace="cplots_ledger_restart",template="test_empty",timeoutTicks=100)
    public static void previousJvmProtectionAndMaintenanceSurvive(GameTestHelper h) {
        h.assertFalse(net.neoforged.fml.ModList.get().isLoaded("blockmigrator"),"BlockMigrator unexpectedly installed");
        h.assertFalse(net.neoforged.fml.ModList.get().isLoaded("calemicrime"),"Obsolete CalemiCrime systems unexpectedly installed");
        h.assertTrue(PersistentPlots.ledger().paused,"Separate JVM lost maintenance pause");
        var lease=PersistentPlots.ledger().leases.get(PersistentPlotGameTests.RESTART_LEASE);
        h.assertTrue(lease!=null && lease.tenant!=null,"Separate JVM lost unloaded tenant");
        h.assertTrue(lease.expires-PersistentPlots.now()>21000,"Separate JVM lost over-cap time addition or advanced paused rent");
        h.assertValueEqual(lease.overrides[0],(byte)1,"Separate JVM lost tenant override");
        var nether=h.getLevel().getServer().getLevel(Level.NETHER);
        h.assertTrue(RegionHelper.getPrioritizedRegionProfile(new Location(nether,0,100,0),0)!=null,"Separate JVM lost unloaded global definition");
        h.assertTrue(RegionHelper.getPrioritizedRegionProfile(new Location(h.getLevel(),0,100,0),0)==null,"Global definition crossed dimensions after restart");
        PersistentPlots.pause(false);
        lease.expires=PersistentPlots.now(); PersistentPlots.expire();
        h.assertTrue(lease.tenant==null,"Unloaded expiry granted recovery grace");
        h.assertValueEqual(lease.resetSince,lease.expires,"Unloaded expiry reset delay did not start at deadline");
        PersistentPlots.ledger().regions.remove(PersistentPlotGameTests.RESTART_REGION);
        PersistentPlots.ledger().leases.remove(PersistentPlotGameTests.RESTART_LEASE);
        RegionHelper.allProfiles.remove(new RegionHelper.RegionKey(Level.NETHER,new net.minecraft.core.BlockPos(24000,100,24000)));
        PersistentPlots.save(); h.succeed();
    }
}
