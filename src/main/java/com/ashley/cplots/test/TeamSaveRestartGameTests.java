package com.ashley.cplots.test;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("cplots_team_saves_restart") @PrefixGameTestTemplate(false)
public final class TeamSaveRestartGameTests {
    @GameTest(templateNamespace="cplots_team_saves_restart",template="test_empty",timeoutTicks=400)
    public static void savedTeamsSurviveSeparateProcess(GameTestHelper h) {
        TeamSaveGameTests.check(h);TeamSaveGameTests.repeated(h,1000);
        h.getLevel().getServer().saveEverything(true,true,true);h.succeed();
    }
}
