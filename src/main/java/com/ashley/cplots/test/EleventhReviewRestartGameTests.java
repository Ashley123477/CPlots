package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.api.util.helper.PlotTemplateSafety;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cplots_eleventh_review_restart") @PrefixGameTestTemplate(false)
public final class EleventhReviewRestartGameTests {
    @GameTest(templateNamespace="cplots_eleventh_review_restart", template="test_empty")
    public static void previousJvmSnapshotRestoresRidingTreesAndInventories(GameTestHelper h) throws Exception {
        EleventhReviewGameTests.atCheckpoint(h, () -> {
        var level = h.getLevel(); level.getChunkAt(EleventhReviewGameTests.CHECKPOINT);
        var block = (RegionProtectorBlockEntity) level.getBlockEntity(EleventhReviewGameTests.CHECKPOINT);
        h.assertTrue(block != null, "Native protector checkpoint was not saved");
        h.assertTrue(PlotTemplateSafety.canRead(level, EleventhReviewGameTests.id(block)), "Previous JVM snapshot cannot be read");
        var old = level.getEntities((Entity) null, block.profile.getRegion(), entity -> true);
        h.assertTrue(block.loadPlot(level), "Previous JVM mounted snapshot failed to load");
        h.assertTrue(old.stream().allMatch(Entity::isRemoved), "Restart reset retained old entities");
        EleventhReviewGameTests.assertForest(h, block);
        level.setChunkForced(EleventhReviewGameTests.CHECKPOINT.getX() >> 4, EleventhReviewGameTests.CHECKPOINT.getZ() >> 4, false);
        h.succeed();
        });
    }
}
