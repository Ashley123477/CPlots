package com.ashley.cplots.event;

import com.ashley.cplots.file.PlayerDataFile;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.team.RegionTeam;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamRank;
import dev.ftb.mods.ftbteams.api.event.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class FTBTeamsEventListener {
    public static void registerEvents() {
        TeamEvent.CREATED.register(event -> syncTeam(event.getTeam()));
        TeamEvent.PROPERTIES_CHANGED.register(event -> syncTeam(event.getTeam()));
        TeamEvent.DELETED.register(event -> {
            if (event.getTeam().isPartyTeam()) {
                RegionTeam team = getRegionTeam(event.getTeam().getId());
                if (team != null) team.delete();
            }
        });
        TeamEvent.PLAYER_JOINED_PARTY.register(event -> {
            RegionTeam team = syncTeam(event.getTeam());
            if (team != null) {
                Map<UUID, String> members = memberNames(event.getTeam());
                members.put(event.getPlayer().getUUID(), event.getPlayer().getName().getString());
                team.syncPartyMembers(members, event.getTeam().getOwner());
            }
        });
        TeamEvent.PLAYER_LEFT_PARTY.register(event -> {
            RegionTeam team = getRegionTeam(event.getTeam().getId());
            if (team != null) team.removeMember(event.getPlayerId());
        });
        TeamAllyEvent.ADD_ALLY.register(event -> updateAllies(event, true));
        TeamAllyEvent.REMOVE_ALLY.register(event -> updateAllies(event, false));
        TeamEvent.OWNERSHIP_TRANSFERRED.register(event -> {
            RegionTeam team = getRegionTeam(event.getTeam().getId());
            if (team != null) {
                UUID owner = event.getTo() != null ? event.getTo().getUUID()
                        : event.getToProfile() != null ? event.getToProfile().getId() : event.getTeam().getOwner();
                team.changeOwner(owner);
            }
        });
    }

    private static Map<UUID, String> memberNames(Team team) {
        Map<UUID, String> members = new LinkedHashMap<>();
        for (UUID id : team.getMembers()) members.put(id, playerName(id));
        members.putIfAbsent(team.getOwner(), playerName(team.getOwner()));
        return members;
    }

    private static String playerName(UUID id) {
        var server = FTBTeamsAPI.api().getManager().getServer();
        var player = server == null ? null : server.getPlayerList().getPlayer(id);
        return player == null ? PlayerDataFile.getPlayerNameByUUID(id) : player.getName().getString();
    }

    private static RegionTeam syncTeam(Team ftbTeam) {
        if (!ftbTeam.isPartyTeam() || !FTBTeamsAPI.api().isManagerLoaded()) return null;
        RegionTeam team = getRegionTeam(ftbTeam.getId());
        if (team == null) team = RegionTeam.create(ftbTeam.getShortName(), null, ftbTeam.getId());
        if (!team.getName().equals(ftbTeam.getShortName())) team.setName(ftbTeam.getShortName());
        team.syncPartyMembers(memberNames(ftbTeam), ftbTeam.getOwner());
        return team;
    }

    private static void updateAllies(TeamAllyEvent event, boolean allied) {
        if (!event.getTeam().isPartyTeam()) return;
        RegionTeam team = getRegionTeam(event.getTeam().getId());
        if (team == null) return;
        for (var profile : event.getPlayers()) team.setAlly(profile.getId(), profile.getName(), allied);
    }

    public static void syncExistingTeams() {
        if (!FTBTeamsAPI.api().isManagerLoaded()) return;
        for (Team ftbTeam : FTBTeamsAPI.api().getManager().getTeams()) {
            RegionTeam team = syncTeam(ftbTeam);
            if (team != null) {
                team.getAllies().clear();
                ftbTeam.getPlayersByRank(TeamRank.ALLY).forEach((id, rank) -> {
                    if (rank == TeamRank.ALLY) team.setAlly(id, playerName(id), true);
                });
            }
        }
        RegionTeamsFile.save();
    }

    private static RegionTeam getRegionTeam(UUID id) {
        return RegionTeamsFile.teams.stream().filter(team -> team.getId().equals(id)).findFirst().orElse(null);
    }
}
