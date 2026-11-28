package com.ashley.cplots.client;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Distance is to the closest point on the region, never its protector. */
public final class BoundaryVisibility {
    private BoundaryVisibility() {}
    public static int distanceChunks(int configured, int renderDistance) {
        return configured == 0 ? renderDistance : Math.min(configured, renderDistance);
    }
    public static boolean withinDistance(AABB bounds, Vec3 camera, int chunks) {
        double dx = Math.max(Math.max(bounds.minX - camera.x, camera.x - bounds.maxX), 0);
        double dy = Math.max(Math.max(bounds.minY - camera.y, camera.y - bounds.maxY), 0);
        double dz = Math.max(Math.max(bounds.minZ - camera.z, camera.z - bounds.maxZ), 0);
        double blocks = chunks * 16.0;
        return dx * dx + dy * dy + dz * dz <= blocks * blocks;
    }
    public static boolean enabled(boolean setting, boolean hitboxes, boolean hasPlayer) {
        return setting && hitboxes && hasPlayer;
    }
    public static boolean showRegion(boolean global, boolean typed, boolean creative, boolean spectator) {
        return !global && (typed || creative || spectator);
    }
}
