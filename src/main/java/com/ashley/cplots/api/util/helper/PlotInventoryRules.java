package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.mixin.CompoundContainerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Hoppers may automate one plot, but cannot reach protected inventories across its boundary. */
public final class PlotInventoryRules {
    private PlotInventoryRules() { }
    private static RegionProfile domain(Level level,BlockPos pos) {
        RegionProfile selected=null;
        for (var profile:RegionHelper.allProfiles.values())
            if (profile.getLevel()==level && !profile.isGlobal() && profile.getRegion().contains(Vec3.atCenterOf(pos)) && RegionHelper.precedes(profile,selected)) selected=profile;
        return selected;
    }
    private static List<BlockPos> positions(Level level,Object inventory) {
        if (inventory instanceof CompoundContainerAccessor pair) {
            var result=new ArrayList<>(positions(level,pair.cplots$first())); result.addAll(positions(level,pair.cplots$second())); return result;
        }
        BlockPos pos=inventory instanceof BlockPos cell ? cell : inventory instanceof BlockEntity block ? block.getBlockPos()
                : inventory instanceof Entity entity ? entity.blockPosition()
                : inventory instanceof Hopper hopper ? BlockPos.containing(hopper.getLevelX(),hopper.getLevelY(),hopper.getLevelZ()) : null;
        if (pos==null) return List.of();
        var state=level.getBlockState(pos);
        // The block capability can expose both chest halves even when its owner is only one half.
        if (!(inventory instanceof Entity) && state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE)
            return List.of(pos,pos.relative(ChestBlock.getConnectedDirection(state)));
        return List.of(pos);
    }
    public static boolean allows(Level level,Object source,Object destination) {
        if (level==null || level.isClientSide || RegionHelper.allProfiles.isEmpty()) return true;
        for (var from:positions(level,source)) for (var to:positions(level,destination)) {
            var domain=domain(level,from);
            if (domain!=null && domain==domain(level,to)) continue;
            if (RegionHelper.handleEventCancellation(null,level,null,new Location(level,from),2)
                    || RegionHelper.handleEventCancellation(null,level,null,new Location(level,to),2)) return false;
        }
        return true;
    }
}
