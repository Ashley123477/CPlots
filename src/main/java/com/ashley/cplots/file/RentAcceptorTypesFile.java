package com.ashley.cplots.file;

import com.ashley.cplots.api.util.helper.FileHelper;
import com.google.gson.reflect.TypeToken;

import java.util.HashMap;
import java.util.Map;

public class RentAcceptorTypesFile {

    // Map to store the list of rent acceptor types and their limits
    public static Map<String, Integer> list;

    /**
     * Initializes the file and loads the rent acceptor types.
     */
    public static void init() {
        // Reads the file or creates it with default values if it doesn't exist
        list = FileHelper.readFileOrCreate("RentAcceptorTypes", getDefaults(), new TypeToken<Map<String, Integer>>() {});
    }

    /**
     * Provides default rent acceptor types and limits.
     *
     * @return A map of default rent acceptor types and their limits.
     */
    private static Map<String, Integer> getDefaults() {
        Map<String, Integer> map = new HashMap<>();
        map.put("Residential", 3);
        map.put("Commercial", 2);

        return map;
    }

    /**
     * Retrieves the limit for a specific rent acceptor type.
     *
     * @param type The type of rent acceptor.
     * @return The limit for the specified type, or 100 if the type is not found.
     */
    public static int getLimit(String type) {
        return list.getOrDefault(type, 100);
    }
}
