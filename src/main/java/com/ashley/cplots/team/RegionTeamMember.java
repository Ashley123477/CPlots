package com.ashley.cplots.team;

import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public class RegionTeamMember extends RegionTeamPlayer {

    private boolean isOwner = false;

    // Constructor for online players
    public RegionTeamMember(Player player) {
        super(player);
    }

    // Constructor for offline players using just UUID
    public RegionTeamMember(UUID id) {
        super(id, getOfflinePlayerName(id));  // Get the name when offline (could fetch from database or file)
    }

    public boolean isOwner() {
        return isOwner;
    }

    public void setOwnerStatus(boolean value) {
        isOwner = value;
    }

    public void setName(String newName) {
        this.name = newName;  // Set the name field from RegionTeamPlayer
    }

    private static String getOfflinePlayerName(UUID playerUUID) {
        // You can fetch the name from a stored database or a lookup table of previously encountered offline players
        // For now, return "Unknown Player" if not found in a local cache
        return "Unknown Player";
    }
}
