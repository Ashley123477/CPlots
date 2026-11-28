package com.ashley.cplots.event;

import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class RegionProfilesCleanEvents {

    @SubscribeEvent
    public void onWorldTick(LevelTickEvent.Post event) {

        if (event.getLevel().isClientSide()) {
            return;
        }

        if (event.getLevel().getGameTime() % 20 == 0) {

            RegionHelper.allProfiles.entrySet().removeIf(entry ->
                    entry.getValue().getLevel() == event.getLevel()
                    && event.getLevel().isLoaded(entry.getKey().pos())
                    && !event.getLevel().getBlockState(entry.getKey().pos()).is(com.ashley.cplots.registry.BlockRegistry.REGION_PROTECTOR.get()));
        }
    }
}
