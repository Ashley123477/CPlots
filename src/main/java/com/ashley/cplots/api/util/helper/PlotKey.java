package com.ashley.cplots.api.util.helper;

/** Definition names and editable references share the existing packet's 100-character contract. */
public final class PlotKey {
    public static final int MAX_LENGTH = 100;
    private PlotKey() {}
    public static boolean valid(String key) {
        return key != null && !key.isBlank() && key.length() <= MAX_LENGTH && key.equals(key.trim());
    }
    public static boolean validReference(String key) { return key != null && (key.isEmpty() || valid(key)); }
    public static void requireValid(String key) {
        if (!valid(key)) throw new IllegalArgumentException("Plot key must be nonblank, trimmed and at most " + MAX_LENGTH + " characters");
    }
}
