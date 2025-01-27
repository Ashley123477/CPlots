package com.ashley.cplots.event;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.config.CPlotsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class MineGeneratorNightVisionEffectEvent {

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        // Only run this logic on the server-side
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide()) {
            return;
        }

        // Check if night vision effect is enabled
        if (!CPlotsConfig.COMMON.enableNightVisionEffect.get()) {
            return;
        }

        Player player = event.player;
        Level level = player.level();
        BlockPos playerPos = player.blockPosition();

        // Check if the player is inside a MineGenerator region
        if (isPlayerInsideMineRegion(level, playerPos)) {
            MobEffectInstance nightVision = new MobEffectInstance(MobEffects.NIGHT_VISION, 200, 0, false, false);
            player.addEffect(nightVision);
        } else {
            if (player.hasEffect(MobEffects.NIGHT_VISION)) {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }
        }
    }

    private boolean isPlayerInsideMineRegion(Level level, BlockPos pos) {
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
