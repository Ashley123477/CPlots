package com.ashley.cplots.mixin;

import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.Hopper;
import net.neoforged.neoforge.items.*;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.Optional;

@Mixin(VanillaInventoryCodeHooks.class)
public interface VanillaInventoryHooksInvoker {
    @Invoker(value="getSourceItemHandler",remap=false)
    static Optional<Pair<IItemHandler,Object>> cplots$source(Level level,Hopper hopper) { throw new AssertionError(); }
    @Invoker(value="getAttachedItemHandler",remap=false)
    static Optional<Pair<IItemHandler,Object>> cplots$attached(Level level,BlockPos pos,Direction direction) { throw new AssertionError(); }
}
