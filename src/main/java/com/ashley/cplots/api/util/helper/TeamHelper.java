package com.ashley.cplots.api.util.helper;

import net.neoforged.fml.ModList;

public class TeamHelper {

    public static boolean isFTBTeamsLoaded() {
        return ModList.get().isLoaded("ftbteams");
    }

    public static void convertFTBTeamsToRegionTeams() {
        if (!isFTBTeamsLoaded()) {
            // Logic to iterate through stored team data and convert
        }
    }
}
