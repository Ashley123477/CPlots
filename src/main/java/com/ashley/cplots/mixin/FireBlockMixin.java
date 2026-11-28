package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotEnvironmentRules;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    // Guard before onCaughtFire: TNT and modded callbacks may mutate the world themselves.
    @Inject(method="checkBurnOut", at=@At("HEAD"), cancellable=true)
    private void cplots$guardBurn(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) {
        if (!PlotEnvironmentRules.allows(level,pos,0) || !PlotEnvironmentRules.allows(level,pos,1)) ci.cancel();
    }

    @Redirect(method="tick", at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean cplots$guardSpread(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState state, int flags) {
        // Existing flames may age and extinguish normally.
        return (level.getBlockState(pos).is(Blocks.FIRE) || PlotEnvironmentRules.allows(level,pos,1)) && level.setBlock(pos,state,flags);
    }
}
