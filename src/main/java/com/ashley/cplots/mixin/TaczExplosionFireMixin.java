package com.ashley.cplots.mixin;

import com.ashley.cplots.compat.TaczProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** TaCZ uses vanilla explosion finalization, including its direct fire placements. */
@Mixin(Explosion.class)
public abstract class TaczExplosionFireMixin {
    @Redirect(method="finalizeExplosion",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean cplots$guardExplosionFire(Level level,BlockPos pos,BlockState state) {
        var explosion=(Explosion)(Object)this;
        if(TaczProtection.isTaczExplosion(explosion) && TaczProtection.denied(level,pos,
                explosion.getIndirectSourceEntity() instanceof Player player?player:null,1)) return false;
        return level.setBlockAndUpdate(pos,state);
    }
}
