package com.ashley.cplots.api.util.helper;

/** Exact proportional refill prices for the supported integer-second duration contract. */
public final class RentPrice {
    private RentPrice() {}

    public static long quote(long fullPrice, int duration, int remaining) {
        if (fullPrice <= 0) return 0;
        if (duration <= 0) throw new IllegalArgumentException("Rent duration must be positive");
        long missing = duration - Math.min(duration, Math.max(0, remaining));
        // remainder and missing are at most Integer.MAX_VALUE. Their product plus duration - 1
        // fits in a long; the combined quotient is bounded by fullPrice, including Long.MAX_VALUE.
        long whole = fullPrice / duration;
        long remainder = fullPrice % duration;
        return whole * missing + (remainder * missing + duration - 1L) / duration;
    }
}
