package com.ashley.cplots.event;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.config.CPlotsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class MineGeneratorNightVisionEffectEvent {

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        // Only run this logic on the server-side
        if (event.getEntity().level().isClientSide()) {
            return;
        }

        // Check if night vision effect is enabled
        if (!CPlotsConfig.COMMON.enableNightVisionEffect.get()) {
            return;
        }

        Player player = event.getEntity();
        Level level = player.level();
        BlockPos playerPos = player.blockPosition();

        if (player.tickCount % 40 == 0 && com.ashley.cplots.api.util.helper.MineRegions.contains(level, player.position())) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, false, false));
        }
    }
}
