package com.ashley.cplots.event;

import com.ashley.cplots.api.util.helper.NotifyHelper;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.calemi.ccore.api.general.Location;
import com.mrcrayfish.guns.event.GunFireEvent;
import com.mrcrayfish.guns.event.GunProjectileHitEvent;
import com.mrcrayfish.guns.entity.ProjectileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public class CGMEventHandler {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBulletHit(GunProjectileHitEvent event) {
        // Retrieve the projectile and level
        ProjectileEntity projectile = event.getProjectile();
        Level level = projectile.level(); // Get the level from the projectile

        // Convert the Vec3 position from the RayTrace to a BlockPos
        BlockPos locationPos = new BlockPos(
                (int) event.getRayTrace().getLocation().x(),
                (int) event.getRayTrace().getLocation().y(),
                (int) event.getRayTrace().getLocation().z()
        );

        // Create a Location object
        Location location = new Location(level, locationPos);

        // Attempt to get the shooter of the projectile
        LivingEntity shooter = projectile.getShooter();
        if (shooter instanceof Player player) {
            // Check if rule 3 (Entity Hurting) is enforced in the region
            if (RegionHelper.handleEventCancellation(event, level, null, location, 3)) {
                sendErrorMessage(player); // Notify the shooter
                event.setCanceled(true);   // Cancel the event
            }
        }
    }




    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkGunFire(GunFireEvent event) {
        Player shooter = event.getEntity();
        Level level = shooter.level();
        Location shooterLocation = new Location(shooter);

        if (RegionHelper.handleEventCancellation(event, level, null, shooterLocation, 5)) {
            sendErrorMessage(shooter);
            event.setCanceled(true);
        }
    }

    private void sendErrorMessage(Player player) {
        NotifyHelper.errorHotbar(player, "You cannot do that in this area!");
    }
}
