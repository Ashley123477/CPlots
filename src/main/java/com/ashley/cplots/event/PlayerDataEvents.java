package com.ashley.cplots.event;

import com.ashley.cplots.file.PlayerDataFile;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.main.CPlots;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class PlayerDataEvents {
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String name = player.getName().getString();
        PlayerDataFile.addOrUpdatePlayerData(player.getUUID(), name);
        for (var team : RegionTeamsFile.teams) {
            for (var member : team.getMembers()) if (member.getID().equals(player.getUUID())) member.setName(name);
            for (var ally : team.getAllies()) if (ally.getID().equals(player.getUUID())) ally.name = name;
        }
        RegionTeamsFile.save();
        if (CPlots.isModLoaded("ftbteams")) FTBTeamsEventListener.syncExistingTeams();
    }
}
