package com.ashley.cplots.persistence;

import java.util.*;

/** World-owned state. Deadlines use epoch seconds less completed maintenance time. */
public final class PlotLedger {
    public int version = 1;
    public boolean indexed;
    public boolean paused;
    public long pauseStarted;
    public long pausedSeconds;
    public Map<String, Region> regions = new LinkedHashMap<>();
    public Map<String, Lease> leases = new LinkedHashMap<>();
    public Set<UUID> endedTenancies = new LinkedHashSet<>();

    public long now(long epoch) { return (paused ? pauseStarted : epoch) - pausedSeconds; }
    public boolean pause(long epoch) {
        if (paused) return false;
        pauseStarted = epoch; paused = true; return true;
    }
    public boolean resume(long epoch) {
        if (!paused) return false;
        pausedSeconds = Math.addExact(pausedSeconds, Math.max(0, epoch - pauseStarted));
        paused = false; return true;
    }
    public boolean expire(long epoch, java.util.function.Predicate<UUID> teamExists) {
        boolean changed = false;
        long time = now(epoch);
        for (Lease lease : leases.values()) {
            if (lease.tenant != null && (lease.expires <= time || !teamExists.test(lease.tenant))) {
                lease.resetSince = Math.min(time, lease.expires);
                // A deleted team's unused time must not discount the next tenant's first payment.
                lease.expires = Math.min(time, lease.expires);
                lease.releaseSecurity();
                endedTenancies.add(lease.tenancyId);
                lease.tenant = null; lease.tenantName = ""; changed = true;
            }
        }
        return changed;
    }
    public int count(UUID tenant, String type) {
        return (int) leases.values().stream().filter(l -> tenant.equals(l.tenant) && type.equalsIgnoreCase(l.type)).count();
    }
    public int addTime(String key, long seconds) {
        if (seconds <= 0) throw new IllegalArgumentException("Time must be positive");
        Lease lease = leases.get(key);
        if (lease == null || lease.tenant == null) return 0;
        lease.expires = Math.addExact(lease.expires, seconds); return 1;
    }
    public int addTimeToAll(long seconds) {
        if (seconds <= 0) throw new IllegalArgumentException("Time must be positive");
        // Validate before changing any deadline.
        leases.values().stream().filter(l -> l.tenant != null).forEach(l -> Math.addExact(l.expires, seconds));
        int count = 0;
        for (String key : leases.keySet()) count += addTime(key, seconds);
        return count;
    }
    public static String key(String dimension, int x, int y, int z) { return dimension + "@" + x + "," + y + "," + z; }
    public static boolean pvpAllowed(byte attacker, byte victim) { return attacker == 1 && victim == 1; }
    public static class Position {
        public String dimension;
        public int x, y, z;
        public String key() { return PlotLedger.key(dimension, x, y, z); }
    }
    public static final class Region extends Position {
        public int offsetX, offsetY, offsetZ, sizeX = 1, sizeY = 1, sizeZ = 1, priority, type;
        public boolean global;
        public byte[] rules = new byte[6];
        public String leaseKey;
    }
    public static final class Lease extends Position {
        public UUID tenant;
        // Absence on a vacant legacy record means unknown history, never an inferred release.
        public UUID tenancyId;
        public boolean securityReleased;
        public void beginTenancy() { tenancyId = UUID.randomUUID(); securityReleased = false; }
        public void releaseSecurity() {
            if (tenancyId == null || securityReleased) tenancyId = UUID.randomUUID();
            securityReleased = true;
        }
        public String tenantName = "", type = "", fileKey = "";
        public long expires, resetSince = Long.MAX_VALUE, resetDelay = 60, cost = 1;
        public float hours = 1;
        public boolean autoReset, reset = true;
        public byte[] overrides = new byte[6];
    }
}
