package com.ashley.cplots.client;

import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** No Minecraft client classes: block-entity lifecycle calls are dedicated-server safe.
 * Only received, currently loaded client protectors are available. Never uses the server index.
 */
public final class ClientRegionProfiles {
    public static final LevelScopedBoundaryCache<Level, BlockPos, RegionProtectorBlockEntity> CACHE =
            new LevelScopedBoundaryCache<>();
    public static void loaded(RegionProtectorBlockEntity protector) {
        Level level = protector.getLevel();
        if (level != null && level.isClientSide) CACHE.put(level, protector.getBlockPos(), protector);
    }
    public static void removed(RegionProtectorBlockEntity protector) {
        Level level = protector.getLevel();
        if (level != null && level.isClientSide) CACHE.remove(level, protector.getBlockPos(), protector);
    }
}
