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
        list = readCandidate();
    }

    /** Validate without replacing the active type map. */
    public static Map<String, Integer> readCandidate() {
        // Reads the file or creates it with default values if it doesn't exist
        Map<String, Integer> candidate = FileHelper.readFileOrCreate("RentAcceptorTypes", getDefaults(), new TypeToken<Map<String, Integer>>() {});
        com.ashley.cplots.api.util.helper.RentType.requireUnique(candidate.keySet());
        candidate.forEach((name, limit) -> {
            if (limit == null || limit < 0) throw new IllegalArgumentException("Rent type limit must be nonnegative: " + name);
        });
        return Map.copyOf(candidate);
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
        return list.getOrDefault(canonicalType(type), 100);
    }

    /** Also handles legacy ledger/NBT type spellings without rewriting tenancy state. */
    public static String canonicalType(String type) {
        return list.keySet().stream().filter(key -> key.equalsIgnoreCase(type)).sorted().findFirst().orElse(type);
    }
}
