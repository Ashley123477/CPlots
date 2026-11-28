package com.ashley.cplots.api.util.helper;

import java.util.function.LongSupplier;

/** Screen-owned sampled balance. Rendering reads the sample without traversing a network. */
public final class RentBankBalance {
    public static final int REFRESH_TICKS = 20;
    private boolean sampled;
    private long lastTick;
    private long balance = -1;
    public long balance() { return balance; }
    public void refresh(long tick, boolean hasWallet, LongSupplier lookup) {
        if (hasWallet) { sampled = false; balance = -1; return; }
        if (!sampled || tick < lastTick || tick - lastTick >= REFRESH_TICKS) {
            balance = lookup.getAsLong(); lastTick = tick; sampled = true;
        }
    }
}
