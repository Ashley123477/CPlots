package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cplots_second_review_restart") @PrefixGameTestTemplate(false)
public final class SecondReviewRestartGameTests {
    @GameTest(templateNamespace="cplots_second_review_restart",template="test_empty",timeoutTicks=200)
    public static void interruptedMinePassResumesAfterNativeDiskReload(GameTestHelper h) {
        var level=h.getLevel(); var pos=SecondReviewGameTests.CHECKPOINT;
        level.getChunk(pos);
        var mine=(MineGeneratorBlockEntity)level.getBlockEntity(pos);
        h.assertTrue(mine!=null,"Checkpoint mine missing from native world save");
        h.assertValueEqual(mine.getRemainingTimeToFill(),0,"Restart discarded the pending reset");
        var start=pos.offset(1,0,1); var end=start.offset(15,15,15);
        for(int x=start.getX()>>4;x<=end.getX()>>4;x++) for(int z=start.getZ()>>4;z<=end.getZ()>>4;z++) level.getChunk(x,z);
        h.assertTrue(level.getBlockState(end).is(Blocks.DIRT),"Checkpoint completed before restart");
        // This far-away fixture is loaded without a ticking ticket. Supply its first block tick explicitly.
        MineGeneratorBlockEntity.tick(level,pos,mine.getBlockState(),mine);
        h.runAfterDelay(6,()->{
            h.assertTrue(level.getBlockState(end).is(Blocks.DIAMOND_BLOCK),"Interrupted pass did not regenerate remaining blocks after restart");
            h.assertValueEqual(mine.getItem(0).getCount(),7,"Restart consumed the palette");
            h.assertTrue(mine.getRemainingTimeToFill()>0,"Restarted pass did not finish its countdown transition");
            h.succeed();
        });
    }
}
