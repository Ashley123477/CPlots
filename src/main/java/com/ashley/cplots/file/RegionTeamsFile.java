package com.ashley.cplots.file;

import com.ashley.cplots.api.util.helper.FileHelper;
import com.ashley.cplots.team.RegionTeam;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class RegionTeamsFile {

    private static final String FILE_NAME = "RegionTeams"; // Centralize the file name
    public static ArrayList<RegionTeam> teams;

    /**
     * Initializes the teams list by reading from the file or creating a new list if the file does not exist.
     */
    public static void init() {
        teams = FileHelper.readFileOrCreate(FILE_NAME, new ArrayList<>(), new TypeToken<ArrayList<RegionTeam>>() {});
    }

    /**
     * Saves the current teams list to the file, removing any teams that have no members.
     */
    public static void save() {
        if (teams == null) {
            teams = new ArrayList<>();
        }

        // Filter out empty teams - to prevent saving empty teams (if needed)
        List<RegionTeam> teamsToRemove = new ArrayList<>();
        for (RegionTeam team : teams) {
            if (team.getMembers().isEmpty()) {
                teamsToRemove.add(team);
            }
        }

        teams.removeAll(teamsToRemove);

        // Save the updated list to the file
        FileHelper.saveToFile(FILE_NAME, teams);
    }

    public static boolean containsTeam(UUID teamID) {
        return teams.stream().anyMatch(team -> team.getId().equals(teamID));
    }

    public static RegionTeam getTeamByName(String name) {
        return teams.stream()
                .filter(t -> t.getName().split("#")[0].equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }
}
