package com.ashley.cplots.event;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.helper.NotifyHelper;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.main.CPlots;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
/** Optional CGM integration without loading Forge-only gun classes. */
public final class CGMEventHandler {
    @SuppressWarnings("unchecked")
    public static void register() {
        for (String name : new String[]{"GunFireEvent", "GunProjectileHitEvent"}) {
            try {
                Class<?> type = Class.forName("com.mrcrayfish.guns.event." + name);
                if (Event.class.isAssignableFrom(type)) {
                    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, (Class<Event>) type, CGMEventHandler::handle);
                }
            } catch (ClassNotFoundException | LinkageError e) {
                CPlots.LOGGER.warn("CGM protection event unavailable: {}", name);
            }
        }
    }
    private static void handle(Event event) {
        try {
            Player player;
            Location location;
            int rule;
            if (event.getClass().getSimpleName().equals("GunFireEvent")) {
                player = (Player) event.getClass().getMethod("getEntity").invoke(event);
                location = new Location(player);
                rule = 5;
            } else {
                Entity projectile = (Entity) event.getClass().getMethod("getProjectile").invoke(event);
                Object shooter = projectile.getClass().getMethod("getShooter").invoke(projectile);
                if (!(shooter instanceof Player found)) return;
                player = found;
                HitResult hit = (HitResult) event.getClass().getMethod("getRayTrace").invoke(event);
                location = new Location(projectile.level(), BlockPos.containing(hit.getLocation()));
                rule = 3;
            }
            if (RegionHelper.handleEventCancellation(event, player.level(), player, location, rule)
                    && event instanceof ICancellableEvent cancellable) {
                cancellable.setCanceled(true);
                NotifyHelper.errorHotbar(player, "You cannot do that in this area!");
            }
        } catch (ReflectiveOperationException e) {
            CPlots.LOGGER.error("Cannot process CGM protection event", e);
        }
    }
}
