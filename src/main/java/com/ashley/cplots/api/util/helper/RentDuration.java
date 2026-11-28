package com.ashley.cplots.api.util.helper;

/** One duration contract for definitions, operator packets and persisted terms. */
public final class RentDuration {
    private RentDuration() {}
    public static boolean validHours(float hours) {
        return Float.isFinite(hours) && hours > 0 && hours * 3600d <= Integer.MAX_VALUE;
    }
    /** Positive fractional seconds round up; legacy paid deadlines are never clamped. */
    public static int seconds(float hours) {
        if (!validHours(hours)) throw new IllegalArgumentException("Rent duration must be positive and at most Integer.MAX_VALUE seconds");
        return (int) Math.ceil(hours * 3600d);
    }
}
