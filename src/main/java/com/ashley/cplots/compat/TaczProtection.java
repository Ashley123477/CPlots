package com.ashley.cplots.compat;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.main.CPlots;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.TargetBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import java.util.function.Consumer;

/** Optional TaCZ API bridge. No TaCZ type is linked by CPlots when the mod is absent. */
public final class TaczProtection {
    private TaczProtection() { }
    public static void register() {
        listen("com.tacz.guns.api.event.server.AmmoHitBlockEvent",TaczProtection::blockHit);
        listen("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre",TaczProtection::entityHit);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,TaczProtection::explosion);
    }
    @SuppressWarnings("unchecked")
    private static void listen(String name,Consumer<Event> handler) {
        try {
            Class<?> type=Class.forName(name);
            if(!Event.class.isAssignableFrom(type) || !ICancellableEvent.class.isAssignableFrom(type)) throw new IllegalStateException("Not a cancellable NeoForge event: "+name);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,(Class<Event>)type,handler);
        } catch(ClassNotFoundException | LinkageError | IllegalStateException failure) { CPlots.LOGGER.error("TaCZ protection API unavailable: {}",name,failure); }
    }
    private static Object call(Object value,String method) throws ReflectiveOperationException { return value.getClass().getMethod(method).invoke(value); }
    private static void blockHit(Event event) {
        try {
            Level level=(Level)call(event,"getLevel"); if(level.isClientSide) return;
            var hit=(BlockHitResult)call(event,"getHitResult"); var bullet=(Projectile)call(event,"getAmmo");
            Player player=bullet.getOwner() instanceof Player owner?owner:null;
            BlockPos pos=hit.getBlockPos();
            var block=level.getBlockState(pos).getBlock();
            int rule=block instanceof BellBlock || block instanceof TargetBlock?2:0;
            if(denied(level,pos,player,rule)) {
                ((ICancellableEvent)event).setCanceled(true);
                // TaCZ returns before its normal discard when this event is cancelled.
                // Stop the projectile so a preserved pane cannot become a pass-through barrier.
                bullet.discard();
            }
        } catch(ReflectiveOperationException failure) { ((ICancellableEvent)event).setCanceled(true); CPlots.LOGGER.error("Cannot check TaCZ block-hit protection",failure); }
    }
    private static void entityHit(Event event) {
        try {
            Entity target=(Entity)call(event,"getHurtEntity"); if(target.level().isClientSide) return;
            Entity attacker=(Entity)call(event,"getAttacker");
            if(attacker==null && call(event,"getBullet") instanceof Projectile bullet) attacker=bullet.getOwner();
            if(!allowsDamage(attacker,target)) ((ICancellableEvent)event).setCanceled(true);
        } catch(ReflectiveOperationException failure) { ((ICancellableEvent)event).setCanceled(true); CPlots.LOGGER.error("Cannot check TaCZ entity-hit protection",failure); }
    }
    public static boolean denied(Level level,BlockPos pos,Player player,int rule) {
        return !level.isClientSide && RegionHelper.handleEventCancellation(null,level,player,new Location(level,pos),rule);
    }
    public static boolean allowsPlacement(Projectile bullet,Level level,BlockPos pos) {
        return !denied(level,pos,bullet.getOwner() instanceof Player player?player:null,1);
    }
    public static boolean allowsDamage(Entity attacker,Entity target) {
        if(target.level().isClientSide) return true;
        if(target instanceof Player) return !(attacker instanceof Player player) || RegionHelper.allowsPvp(player,target);
        return !denied(target.level(),target.blockPosition(),attacker instanceof Player player?player:null,3);
    }
    private static void explosion(ExplosionEvent.Detonate event) {
        if(event.getLevel().isClientSide || !isTaczExplosion(event.getExplosion())) return;
        Entity owner=event.getExplosion().getIndirectSourceEntity();
        event.getAffectedEntities().removeIf(target->!allowsDamage(owner,target));
    }
    public static boolean isTaczExplosion(Object explosion) {
        return ModCompat.isInstance(explosion,"com.tacz.guns.util.block.ProjectileExplosion");
    }
}
