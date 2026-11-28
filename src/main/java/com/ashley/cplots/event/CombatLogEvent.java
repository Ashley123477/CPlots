package com.ashley.cplots.event;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.registry.DamageSourceRegistry;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public class CombatLogEvent {
    /** One policy for both the warning and the actual penalty, including unloaded regions. */
    public static boolean penalizesLogout(net.minecraft.world.entity.player.Player player) {
        var server = player.getServer();
        // Shutdown disconnects also fire PlayerLoggedOutEvent. Halt requests precede isStopped().
        return !player.level().isClientSide && server != null && server.isRunning() && !server.isStopped()
                && !player.isCreative() && !player.isSpectator()
                && com.ashley.cplots.config.CPlotsConfig.COMMON.enablePVPLoggingDeath.get()
                && DamageSourceRegistry.COMBAT_LOG != null
                && RegionHelper.resolveRule(new Location(player), player, 5) == RegionRuleSet.RuleOverrideType.ALLOW;
    }

    @SubscribeEvent
    public void warnOnPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.tickCount % 20 == 0 && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && serverPlayer.connection != null && penalizesLogout(player)) {
            com.ashley.cplots.api.util.helper.NotifyHelper.notifyHotbar(player, net.minecraft.ChatFormatting.RED,
                    "[PVP Zone] Disconnecting will kill you!");
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOutEvent(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (penalizesLogout(event.getEntity())) {
            // Keep the normal damage/death pipeline for death messages, inventory and mod hooks.
            event.getEntity().hurt(DamageSourceRegistry.COMBAT_LOG, Float.MAX_VALUE);
        }
    }
}
