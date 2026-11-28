package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotEnvironmentRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.minecraft.world.entity.monster.EnderMan$EndermanLeaveBlockGoal")
public abstract class EndermanPlaceBlockMixin {
    @Inject(method="canPlaceBlock",at=@At("HEAD"),cancellable=true)
    private void cplots$guardPlace(Level level, BlockPos destination, BlockState carried, BlockState existing,
            BlockState below, BlockPos support, CallbackInfoReturnable<Boolean> cir) {
        if (!PlotEnvironmentRules.allows(level,destination,1)) cir.setReturnValue(false);
    }
}
