package com.ashley.cplots.test;

import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.cplots.team.RegionTeamPlayer;
import com.google.gson.Gson;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cplots_team_saves") @PrefixGameTestTemplate(false)
public final class TeamSaveGameTests {
    static final UUID ID=UUID.fromString("d24a66c1-22d2-4152-b399-395245367000");
    static final UUID OWNER=UUID.fromString("d24a66c1-22d2-4152-b399-395245367001");
    static final UUID MEMBER=UUID.fromString("d24a66c1-22d2-4152-b399-395245367002");
    static final UUID ALLY=UUID.fromString("d24a66c1-22d2-4152-b399-395245367003");
    static final UUID INVITED=UUID.fromString("d24a66c1-22d2-4152-b399-395245367004");
    static RegionTeam check(GameTestHelper h) {
        h.assertFalse(net.neoforged.fml.ModList.get().isLoaded("calemicrime"),"CPlots test unexpectedly needs CalemiCrime");
        var team=RegionTeamsFile.teams.stream().filter(t->ID.equals(t.getId())).findFirst().orElseThrow();
        h.assertValueEqual(team.getName(),"team_save_checkpoint","Name changed");
        h.assertValueEqual(team.getOwnerUUID(),OWNER,"Owner changed");
        h.assertValueEqual(team.getMembers().size(),2,"Members changed");
        h.assertTrue(team.getMembers().stream().anyMatch(m->MEMBER.equals(m.getID()) && "Member".equals(m.getName())),"Member identity/name lost");
        h.assertTrue(team.getAllies().stream().anyMatch(a->ALLY.equals(a.getID()) && "Ally".equals(a.getName())),"Ally lost");
        h.assertTrue(team.getInvited().stream().anyMatch(a->INVITED.equals(a.getID()) && "Invited".equals(a.getName())),"Invitation lost");
        return team;
    }
    static void repeated(GameTestHelper h,int count) {
        var gson=new Gson();var expected=gson.toJsonTree(RegionTeamsFile.teams);
        for(int n=0;n<count;n++) {RegionTeamsFile.save();if(n%50==0){RegionTeamsFile.init();h.assertValueEqual(gson.toJsonTree(RegionTeamsFile.teams),expected,"Save/reload changed native team payload");}}
        RegionTeamsFile.init();check(h);
    }
    @GameTest(templateNamespace="cplots_team_saves",template="test_empty",timeoutTicks=400)
    public static void nativeTeamsSurviveRepeatedSaves(GameTestHelper h) {
        var team=RegionTeam.create("team_save_checkpoint",null,ID);
        team.syncPartyMembers(Map.of(OWNER,"Owner",MEMBER,"Member"),OWNER);
        team.setAlly(ALLY,"Ally",true);
        team.getInvited().add(new RegionTeamPlayer(INVITED,"Invited"));
        repeated(h,1000);h.getLevel().getServer().saveEverything(true,true,true);h.succeed();
    }
}
