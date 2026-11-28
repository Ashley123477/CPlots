package com.ashley.cplots.test;

import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.persistence.PersistentPlots;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cplots_sixteenth_review_restart") @PrefixGameTestTemplate(false)
public final class SixteenthReviewRestartGameTests {
    @GameTest(templateNamespace="cplots_sixteenth_review_restart",template="test_empty",timeoutTicks=200)
    public static void committedPaymentAndReconciledNameSurviveFreshJvm(GameTestHelper h) {
        var level=h.getLevel(); var pos=SixteenthReviewGameTests.CHECKPOINT;
        var key=PersistentPlots.key(level,pos); var lease=PersistentPlots.ledger().leases.get(key);
        h.assertTrue(lease!=null && lease.tenant.equals(SixteenthReviewGameTests.TEAM),"Committed payment did not survive restart");
        h.assertValueEqual(lease.tenantName,SixteenthReviewGameTests.RENAMED,"Startup did not reconcile legacy stale labels before chunk load");
        h.assertValueEqual(RegionTeamHelper.getTeam(lease.tenant).getName(),lease.tenantName,"Canonical team/name mismatch after restart");
        SnapshotTestChunks.prepare(h,pos,new BlockPos(1,1,1),()-> {
            var expected=NbtIo.readCompressed(SixteenthReviewGameTests.marker(level),NbtAccounter.unlimitedHeap());
            var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos); h.assertTrue(rent!=null,"Native rent block was not saved"); rent.onLoad();
            h.assertValueEqual(rent.residentTeamName,SixteenthReviewGameTests.RENAMED,"Loaded block label stale after restart");
            h.assertValueEqual(rent.rentExpirySeconds,expected.getLong("expires"),"Restart/rename changed the paid deadline");
            h.assertValueEqual(lease.tenancyId,expected.getUUID("tenancy"),"Restart/rename changed provenance");
            h.assertTrue(rent.getRemainingRentSeconds()>0,"Restart lost paid rent time"); h.succeed();
        });
    }
}
