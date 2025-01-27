package com.ashley.cplots.event;

import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class RegionProfilesCleanEvents {

    @SubscribeEvent
    public void onWorldTick(TickEvent.LevelTickEvent event) {

        if (event.level.isClientSide()) {
            return;
        }

        if (event.level.getGameTime() % 20 == 0) {

            for (BlockPos pos : RegionHelper.allProfiles.keySet()) {

                if (event.level.isLoaded(pos)) {

                    if (!(event.level.getBlockEntity(pos) instanceof RegionProtectorBlockEntity)) {
                        RegionHelper.allProfiles.remove(pos);
                        return;
                    }
                }
            }
        }
    }
}