package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotInventoryRules;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import net.neoforged.neoforge.items.*;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.Optional;

@Mixin(VanillaInventoryCodeHooks.class)
public abstract class HopperInventoryHooksMixin {
    @Redirect(method="extractHook",remap=false,at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/items/VanillaInventoryCodeHooks;getSourceItemHandler(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/entity/Hopper;)Ljava/util/Optional;"))
    private static Optional<Pair<IItemHandler,Object>> cplots$checkCapabilityPull(Level level,Hopper hopper) {
        var from=BlockPos.containing(hopper.getLevelX(),hopper.getLevelY()+1.0,hopper.getLevelZ());
        var result=VanillaInventoryHooksInvoker.cplots$source(level,hopper);
        // An empty result falls back to vanilla; its container path is guarded separately.
        return result.filter(pair->PlotInventoryRules.allows(level,pair.getValue()==null ? from : pair.getValue(),hopper));
    }
    @Redirect(method="insertHook",remap=false,at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/items/VanillaInventoryCodeHooks;getAttachedItemHandler(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Ljava/util/Optional;"))
    private static Optional<Pair<IItemHandler,Object>> cplots$checkCapabilityPush(Level level,BlockPos pos,Direction direction) {
        var result=VanillaInventoryHooksInvoker.cplots$attached(level,pos,direction);
        return result.filter(pair->PlotInventoryRules.allows(level,pos,pair.getValue()==null ? pos.relative(direction) : pair.getValue()));
    }
}
