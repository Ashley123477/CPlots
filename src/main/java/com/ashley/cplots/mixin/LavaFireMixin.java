package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotEnvironmentRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(LavaFluid.class)
public abstract class LavaFireMixin {
    @Redirect(method="randomTick", at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean cplots$guardIgnition(Level level, BlockPos pos, BlockState state) {
        return PlotEnvironmentRules.allows(level,pos,1) && level.setBlockAndUpdate(pos,state);
    }
}
