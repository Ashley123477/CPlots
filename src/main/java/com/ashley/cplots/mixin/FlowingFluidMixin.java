package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotFluidRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    // Run before vanilla's shape cache: fluid-domain decisions depend on positions, not block shapes.
    @Inject(method = "canPassThroughWall", at = @At("HEAD"), cancellable = true)
    private void cplots$containFlow(Direction direction, BlockGetter level, BlockPos from, BlockState state,
            BlockPos to, BlockState target, CallbackInfoReturnable<Boolean> callback) {
        if (!PlotFluidRules.canFlow(level, from, to)) callback.setReturnValue(false);
    }
}
