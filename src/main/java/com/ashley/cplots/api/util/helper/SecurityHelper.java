package com.ashley.cplots.api.util.helper;

import com.ashley.ceconomynextgen.api.security.ISecuredBlock;
import com.ashley.ceconomynextgen.api.security.SecurityProfile;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public class SecurityHelper {

    /**
     * Checks if the given block is accessible by the specified player.
     *
     * @param securedBlock The block that implements ISecuredBlock.
     * @param player       The player attempting to access the block.
     * @return True if the player has access, false otherwise.
     */
    public static boolean isAccessibleBy(ISecuredBlock securedBlock, Player player) {
        if (securedBlock == null || player == null) {
            return false;
        }

        SecurityProfile profile = securedBlock.getSecurityProfile();
        if (profile == null) {
            return false;
        }

        UUID ownerUUID = profile.getOwnerID();

        // Allow access if the player is the direct owner
        if (player.getUUID().equals(ownerUUID)) {
            return true;
        }

        // Check if the owner is part of a RegionTeam and if the player is in the same team
        RegionTeam ownerTeam = RegionTeamHelper.getTeamByPlayerID(ownerUUID);
        RegionTeam playerTeam = RegionTeamHelper.getTeam(player);

        if (ownerTeam != null && playerTeam != null && ownerTeam.equals(playerTeam)) {
            return true; // Player is in the same team as the owner
        }

        return false;
    }

}
