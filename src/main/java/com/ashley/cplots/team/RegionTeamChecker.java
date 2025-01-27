package com.ashley.cplots.team;

import com.ashley.cplots.file.RegionTeamsFile;
import java.util.Optional;
import java.util.UUID;

public class RegionTeamChecker {

    /**
     * Checks if two players belong to the same RegionTeam.
     *
     * @param sourcePlayerID The UUID of the first player.
     * @param targetPlayerID The UUID of the second player.
     * @return true if they are in the same team, false otherwise.
     */
    public static boolean isInSameTeam(UUID sourcePlayerID, UUID targetPlayerID) {
        RegionTeam sourceTeam = getTeamForPlayerID(sourcePlayerID);
        RegionTeam targetTeam = getTeamForPlayerID(targetPlayerID);

        if (targetTeam != null) {
            if (sourceTeam != null && sourceTeam.equals(targetTeam)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Retrieves the owner of the team a player belongs to.
     *
     * @param playerID The UUID of the player.
     * @return An optional containing the owner's UUID if found, otherwise empty.
     */
    public static Optional<UUID> getTeamOwner(UUID playerID) {
        RegionTeam team = getTeamForPlayerID(playerID);
        if (team != null) {
            UUID ownerID = team.getOwnerUUID();
            return Optional.ofNullable(ownerID);
        }
        return Optional.empty();
    }

    /**
     * Retrieves the RegionTeam for a given player UUID.
     *
     * @param playerID The UUID of the player.
     * @return The team if found, otherwise null.
     */
    public static RegionTeam getTeamForPlayerID(UUID playerID) {
        return RegionTeamsFile.teams.stream()
                .filter(team -> team.getMembers().stream()
                        .anyMatch(member -> member.getID().equals(playerID)))
                .findFirst()
                .orElse(null);
    }

    /**
     * Checks if a player is the owner of their team.
     *
     * @param playerID The UUID of the player.
     * @return true if the player is the team owner, false otherwise.
     */
    public static boolean isTeamOwner(UUID playerID) {
        Optional<UUID> ownerID = getTeamOwner(playerID);
        return ownerID.isPresent() && ownerID.get().equals(playerID);
    }
}
