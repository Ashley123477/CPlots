package com.ashley.cplots.team;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class RegionTeamPlayer {

    private final UUID id;
    public String name;

    // Constructor for online players (Player object)
    public RegionTeamPlayer(Player player) {
        this.id = player.getUUID();
        this.name = player.getName().getString();
    }

    // Constructor for offline players (UUID and name)
    public RegionTeamPlayer(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    public void refreshName(Level level) {

        Player player = level.getPlayerByUUID(getID());

        if (player != null) {
            name = player.getName().getString();
        }
    }

    public UUID getID() {
        return id;
    }

    public String getName() {
        return name;
    }
}
