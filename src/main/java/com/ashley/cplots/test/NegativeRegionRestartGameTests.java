package com.ashley.cplots.test;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("cplots_negative_restart") @PrefixGameTestTemplate(false)
public final class NegativeRegionRestartGameTests {
    @GameTest(templateNamespace="cplots_negative_restart",template="test_empty",timeoutTicks=200)
    public static void savedChunkAndUnloadedProtectionSurviveProcessRestart(GameTestHelper h) {
        NegativeRegionGameTests.check(h,true);
    }
}
