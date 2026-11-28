package com.ashley.cplots.api.util.helper;

/** Shared definition, editor and wire contract. Existing valid 100-character terms remain readable. */
public final class RentType {
    public static final int MAX_LENGTH = 100;
    private RentType() {}
    public static boolean valid(String type) {
        return type != null && !type.isBlank() && type.length() <= MAX_LENGTH && type.equals(type.trim());
    }
    public static void requireValid(String type) {
        if (!valid(type)) throw new IllegalArgumentException("Rent type must be nonblank, trimmed and at most " + MAX_LENGTH + " characters");
    }
    public static void requireUnique(java.util.Collection<String> types) {
        var seen = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (String type : types) {
            requireValid(type);
            if (!seen.add(type)) throw new IllegalArgumentException("Duplicate rent type ignoring case: " + type);
        }
    }
}
