package com.ashley.cplots.test;

import com.ashley.cplots.api.util.helper.RentDuration;
import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.persistence.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cplots_review_fixes_restart") @PrefixGameTestTemplate(false)
public final class ReviewFixRestartGameTests {
    @GameTest(templateNamespace="cplots_review_fixes_restart", template="test_empty", timeoutTicks=200)
    public static void previousJvmLongRentAndRepairedMineSurvive(GameTestHelper h) {
        h.assertFalse(net.neoforged.fml.ModList.get().isLoaded("calemicrime"), "CPlots acquired CalemiCrime dependency");
        var lease = PersistentPlots.ledger().leases.get(ReviewFixGameTests.LEASE);
        h.assertTrue(lease != null && lease.tenant != null && lease.tenancyId != null, "Previous JVM lost active tenant/provenance");
        h.assertValueEqual(lease.hours, 9000f, "Long-duration saved terms were rejected or changed");
        h.assertTrue(PersistentPlots.ledger().paused && PersistentPlots.ledger().pausedSeconds >= 3600, "Maintenance adjustment or pause lost");
        h.assertTrue(lease.expires - PersistentPlots.now() > RentDuration.seconds(lease.hours), "Previous JVM lost paid over-cap additions");
        h.assertValueEqual(PersistentPlots.ledger().count(lease.tenant, "Residential"), 3, "Persisted case variants lost ownership count");
        var nether = h.getLevel().getServer().getLevel(Level.NETHER);
        var mine = (MineGeneratorBlockEntity)nether.getBlockEntity(ReviewFixGameTests.CHECKPOINT);
        if (mine == null) { nether.getChunkAt(ReviewFixGameTests.CHECKPOINT); mine = (MineGeneratorBlockEntity)nether.getBlockEntity(ReviewFixGameTests.CHECKPOINT); }
        h.assertTrue(mine != null && mine.hasOuterLayer(), "Corrected mine shell lost across JVM restart");
        h.assertValueEqual(mine.getRegionOffset(), new BlockPos(1,0,0), "Corrected offset lost across JVM restart");
        h.assertValueEqual(mine.getRegionSize(), new BlockPos(3,3,3), "Corrected size lost across JVM restart");
        h.assertTrue(mine.resetMine(), "Corrected mine remained disabled after actual disk reload");
        h.succeed();
    }
}
