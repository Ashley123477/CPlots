package com.ashley.cplots.event;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.config.CPlotsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class MineGeneratorSuffocationEvent {

    @SubscribeEvent
    public void onLivingDamage(LivingDamageEvent event) {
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
            if (isEntityInsideMineRegion(level, entity.blockPosition())) {
                event.setCanceled(true);
            }
        }
    }

    private boolean isEntityInsideMineRegion(Level level, BlockPos pos) {
        for (BlockPos blockPos : BlockPos.betweenClosed(pos.offset(-16, -16, -16), pos.offset(16, 16, 16))) {
            if (level.getBlockEntity(blockPos) instanceof MineGeneratorBlockEntity mineGenerator) {
                if (mineGenerator.getRegion().contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
                    return true;
                }
            }
        }
        return false;
    }
}
