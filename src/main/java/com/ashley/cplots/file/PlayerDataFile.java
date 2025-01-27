package com.ashley.cplots.file;

import com.ashley.cplots.api.util.helper.FileHelper;
import com.ashley.cplots.api.util.helper.PlayerDataHelper;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PlayerDataFile {

    // List to store the player data (UUID and Name)
    public static List<PlayerDataHelper> playerDataList = new ArrayList<>();

    /**
     * Initializes the file and loads the player data.
     */
    public static void init() {
        // Reads the file or creates it with default values if it doesn't exist
        playerDataList = FileHelper.readFileOrCreate("PlayerData", getDefaults(), new TypeToken<List<PlayerDataHelper>>() {});
    }

    /**
     * Provides default player data.
     *
     * @return A list of default player data.
     */
    private static List<PlayerDataHelper> getDefaults() {
        List<PlayerDataHelper> defaultData = new ArrayList<>();
        // You can add default players here if needed
        return defaultData;
    }

    /**
     * Add or update player data.
     *
     * @param uuid The player's UUID.
     * @param name The player's name.
     */
    public static void addOrUpdatePlayerData(UUID uuid, String name) {
        // Check if the player already exists, update if found
        for (PlayerDataHelper data : playerDataList) {
            if (data.getUuid().equals(uuid)) {
                // Update the name if it's different
                if (!data.getName().equals(name)) {
                    data.setName(name);  // Update the name
                    save(); // Save after updating
                }
                return; // Player already exists, no need to add
            }
        }

        // Add new player data if not found
        playerDataList.add(new PlayerDataHelper(uuid, name));
        save(); // Save after adding the new player
    }

    /**
     * Get player name by UUID.
     *
     * @param uuid The player's UUID.
     * @return The player's name, or "Unknown Player" if not found.
     */
    public static String getPlayerNameByUUID(UUID uuid) {
        for (PlayerDataHelper data : playerDataList) {
            if (data.getUuid().equals(uuid)) {
                return data.getName();
            }
        }
        return "Unknown Player";
    }

    /**
     * Save the player data to the file.
     */
    public static void save() {
        FileHelper.saveToFile("PlayerData", playerDataList);
    }
}
