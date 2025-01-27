package com.ashley.cplots.api.util.helper;

import net.minecraftforge.fml.ModList;

public class TeamHelper {

    public static boolean isFTBTeamsLoaded() {
        return ModList.get().isLoaded("ftbteams");
    }

    public static void convertFTBTeamsToRegionTeams() {
        if (!isFTBTeamsLoaded()) {
            System.out.println("[DEBUG] FTBTeams not found, converting to RegionTeams...");
            // Logic to iterate through stored team data and convert
        }
    }
}
