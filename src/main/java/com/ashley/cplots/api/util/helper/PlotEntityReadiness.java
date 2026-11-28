package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.mixin.EntitySectionManagerAccessor;
import com.ashley.cplots.mixin.ServerLevelAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

public final class PlotEntityReadiness {
    private PlotEntityReadiness() { }
    public static boolean ready(ServerLevel level, int chunkX, int chunkZ) {
        long chunk = ChunkPos.asLong(chunkX, chunkZ);
        var manager = ((ServerLevelAccessor) level).cplots$entityManager();
        return manager.areEntitiesLoaded(chunk)
                && ((EntitySectionManagerAccessor) manager).cplots$chunkVisibility().get(chunk).isAccessible();
    }
}
