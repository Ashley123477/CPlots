package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotEnvironmentRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets="net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal")
public abstract class EndermanTakeBlockMixin {
    // Hide only the candidate from this goal; denying removeBlock alone would still give the mob a copy.
    @Redirect(method="tick", at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState cplots$guardTake(Level level, BlockPos pos) {
        return PlotEnvironmentRules.allows(level,pos,0) ? level.getBlockState(pos) : Blocks.AIR.defaultBlockState();
    }
}
