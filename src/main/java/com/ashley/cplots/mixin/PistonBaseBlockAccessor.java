package com.ashley.cplots.mixin;

import net.minecraft.world.level.block.piston.PistonBaseBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PistonBaseBlock.class)
public interface PistonBaseBlockAccessor {
    @Accessor("isSticky") boolean cplots$isSticky();
}
