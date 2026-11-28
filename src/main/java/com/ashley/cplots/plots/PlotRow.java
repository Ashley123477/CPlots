package com.ashley.cplots.plots;

import com.google.gson.JsonObject;
import com.ashley.cplots.file.PlotsFile.PlotEntry;
import java.math.BigDecimal;
import java.util.Set;

public record PlotRow(String plotName, String rentType, float rentTimeHours, long rentCost,
                      boolean autoReset, long resetTimeSeconds) {
    // Captured by the loader on the server thread before starting I/O.
    public static PlotRow read(String key, JsonObject row) {
        com.ashley.cplots.api.util.helper.PlotKey.requireValid(key);
        String type = value(row, "rentType");
        com.ashley.cplots.api.util.helper.RentType.requireValid(type);
        float hours;
        long cost, reset;
        try {
            BigDecimal duration = new BigDecimal(value(row, "rentTimeHours"));
            hours = duration.floatValue();
            if (!com.ashley.cplots.api.util.helper.RentDuration.validHours(hours))
                throw new IllegalArgumentException();
            cost = new BigDecimal(value(row, "rentCost")).longValueExact();
            reset = new BigDecimal(value(row, "resetTimeSeconds")).longValueExact();
            if (cost < 0 || reset < 0 || reset > Integer.MAX_VALUE) throw new IllegalArgumentException();
        } catch (RuntimeException e) { throw new IllegalArgumentException("Invalid plot numeric value"); }
        String auto = value(row, "autoReset");
        if (!auto.equalsIgnoreCase("true") && !auto.equalsIgnoreCase("false")) throw new IllegalArgumentException("Invalid autoReset");
        return new PlotRow(key, type, hours, cost, Boolean.parseBoolean(auto), reset);
    }
    private static String value(JsonObject row, String name) {
        if (!row.has(name) || !row.get(name).isJsonPrimitive()) throw new IllegalArgumentException("Missing plot field");
        return row.get(name).getAsString().trim();
    }
    public PlotEntry entry() { return new PlotEntry(rentType, rentTimeHours, rentCost, autoReset, resetTimeSeconds); }
    public static void validateTypes(java.util.List<PlotRow> rows, Set<String> types) {
        com.ashley.cplots.api.util.helper.RentType.requireUnique(types);
        for (PlotRow row : rows) {
            com.ashley.cplots.api.util.helper.PlotKey.requireValid(row.plotName);
            if (types.stream().noneMatch(t -> t.equalsIgnoreCase(row.rentType))) throw new IllegalArgumentException("Invalid rent type");
        }
    }
}
