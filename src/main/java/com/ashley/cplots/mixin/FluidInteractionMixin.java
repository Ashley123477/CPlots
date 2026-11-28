package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotFluidRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FluidInteractionRegistry.class)
public abstract class FluidInteractionMixin {
    // NeoForge handles adjacent water/lava conversion separately from flowing-fluid movement.
    @Redirect(method="canInteract", remap=false, at=@At(value="INVOKE", target="Lnet/neoforged/neoforge/fluids/FluidInteractionRegistry$HasFluidInteraction;test(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/FluidState;)Z"))
    private static boolean cplots$containInteraction(FluidInteractionRegistry.HasFluidInteraction predicate,
            Level level, BlockPos source, BlockPos neighbor, FluidState state) {
        return PlotFluidRules.canFlow(level,source,neighbor) && predicate.test(level,source,neighbor,state);
    }
}
