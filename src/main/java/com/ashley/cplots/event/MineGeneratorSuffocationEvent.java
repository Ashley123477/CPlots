package com.ashley.cplots.event;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.config.CPlotsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class MineGeneratorSuffocationEvent {

    @SubscribeEvent
    public void onLivingDamage(LivingIncomingDamageEvent event) {
        // Check if suffocation cancellation is enabled
        if (!CPlotsConfig.COMMON.enableSuffocationCancel.get()) {
            return;
        }

        DamageSource source = event.getSource();

        // Check if the damage source corresponds to suffocation (IN_WALL equivalent)
        if (source.is(DamageTypes.IN_WALL)) {
            LivingEntity entity = event.getEntity();
            Level level = entity.level();

            // Check if the entity is within any MineGenerator region
            if (com.ashley.cplots.api.util.helper.MineRegions.contains(level, entity.position())) {
                event.setCanceled(true);
            }
        }
    }

}
