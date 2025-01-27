package com.ashley.cplots.event;

import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.team.RegionTeam;
import com.calemi.ccore.api.general.Location;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class RegionTeamRentAcceptorsCleanEvents {

    @SubscribeEvent
    public void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.level.isClientSide()) {
            return;
        }

        if (event.level.getGameTime() % 20 == 0) {

            for (RegionTeam team : RegionTeamsFile.teams) {
                if (team == null) {
                    System.out.println("[ERROR] Found null RegionTeam during tick event.");
                    continue; // Skip null teams
                }

                if (team.getOwnedRentAcceptorPositions() == null) {
                    return;
                }

                for (RegionTeam.RentAcceptorPos pos : team.getOwnedRentAcceptorPositions()) {
                    Location location = pos.getLocation(event.level);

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
