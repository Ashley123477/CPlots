package com.ashley.cplots.event;

import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.cplots.api.Location;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class RegionTeamRentAcceptorsCleanEvents {

    @SubscribeEvent
    public void onWorldTick(LevelTickEvent.Post event) {
        if (event.getLevel().isClientSide()) {
            return;
        }

        if (event.getLevel().getGameTime() % 20 == 0) {

            for (RegionTeam team : RegionTeamsFile.teams) {
                if (team == null) {
                    continue; // Skip null teams
                }

                if (team.getOwnedRentAcceptorPositions() == null) {
                    return;
                }

                for (RegionTeam.RentAcceptorPos pos : team.getOwnedRentAcceptorPositions()) {
                    if (!pos.matchesDimension(event.getLevel())) continue;
                    Location location = pos.getLocation(event.getLevel());

                    if (location.getLevel().isLoaded(location.getBlockPos())) {

                        if (location.getBlockEntity() == null) {
                            team.removeRentAcceptorPosition(location);
                            return;
                        }

                        if (!(location.getBlockEntity() instanceof RentAcceptorBlockEntity rentAcceptor)) {
                            team.removeRentAcceptorPosition(location);
                            return;
                        }

                        if (rentAcceptor.residentTeamID == null || !rentAcceptor.residentTeamID.equals(team.getId())) {
                            team.removeRentAcceptorPosition(location);
                            return;
                        }
                    }
                }
            }
        }
    }
}
