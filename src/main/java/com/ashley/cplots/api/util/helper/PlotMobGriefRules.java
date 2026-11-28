package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Native destructive mob hooks use the changed cells, including both halves of a door. */
public final class PlotMobGriefRules {
    private PlotMobGriefRules() { }
    public static boolean allows(LivingEntity actor, BlockPos pos, BlockState state) {
        var level=actor.level();
        if(level.isClientSide) return true;
        Player player=actor instanceof Player p ? p : null;
        if(RegionHelper.handleEventCancellation(null,level,player,new Location(level,pos),0)) return false;
        if(state.getBlock() instanceof DoorBlock) {
            var other=state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER ? pos.below() : pos.above();
            if(RegionHelper.handleEventCancellation(null,level,player,new Location(level,other),0)) return false;
        }
        return true;
    }
}
