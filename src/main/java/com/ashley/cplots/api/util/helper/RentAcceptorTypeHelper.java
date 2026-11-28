package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.team.RegionTeam;
import net.minecraft.world.entity.player.Player;

public class RentAcceptorTypeHelper {

    /**
     * Calculates the count of rent acceptors of a specific type for the player's team.
     *
     * @param player   The player whose team will be checked.
     * @param rentType The type of rent acceptor to count.
     * @return The number of rent acceptors of the specified type.
     */
    public static int calculateRentTypeCount(Player player, String rentType) {
        RegionTeam team = RegionTeamHelper.getTeam(player);

        if (team == null) {
            return 0;
        }

        com.ashley.cplots.persistence.PersistentPlots.expireIfNeeded();
        return com.ashley.cplots.persistence.PersistentPlots.active()
                ? com.ashley.cplots.persistence.PersistentPlots.ledger().count(team.getId(), rentType)
                : team.getRentAcceptorCountOfType(player.level(), rentType);
    }
}
