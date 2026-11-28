package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotInventoryRules;
import net.minecraft.core.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {
    @Inject(method="suckInItems",at=@At("HEAD"),cancellable=true)
    private static void cplots$checkPull(Level level,Hopper hopper,CallbackInfoReturnable<Boolean> callback) {
        var from=BlockPos.containing(hopper.getLevelX(),hopper.getLevelY()+1.0,hopper.getLevelZ());
        if (!PlotInventoryRules.allows(level,from,hopper)) callback.setReturnValue(false);
    }
    @Inject(method="ejectItems",at=@At("HEAD"),cancellable=true)
    private static void cplots$checkPush(Level level,BlockPos pos,HopperBlockEntity hopper,CallbackInfoReturnable<Boolean> callback) {
        if (!PlotInventoryRules.allows(level,hopper,pos.relative(hopper.getBlockState().getValue(HopperBlock.FACING)))) callback.setReturnValue(false);
    }
    @Inject(method="tryTakeInItemFromSlot",at=@At("HEAD"),cancellable=true)
    private static void cplots$checkSource(Hopper hopper,Container source,int slot,Direction direction,CallbackInfoReturnable<Boolean> callback) {
        Level level=hopper instanceof BlockEntity block ? block.getLevel() : hopper instanceof net.minecraft.world.entity.Entity entity ? entity.level() : null;
        if (!PlotInventoryRules.allows(level,source,hopper)) callback.setReturnValue(false);
    }
    @Inject(method="addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;",at=@At("HEAD"),cancellable=true)
    private static void cplots$checkTransfer(Container source,Container destination,ItemStack stack,Direction direction,CallbackInfoReturnable<ItemStack> callback) {
        if (!(source instanceof Hopper) && !(destination instanceof Hopper)) return;
        Level level=destination instanceof BlockEntity block ? block.getLevel() : destination instanceof net.minecraft.world.entity.Entity entity ? entity.level()
                : source instanceof BlockEntity block ? block.getLevel() : source instanceof net.minecraft.world.entity.Entity entity ? entity.level() : null;
        if (!PlotInventoryRules.allows(level,source,destination)) callback.setReturnValue(stack);
    }
    @Inject(method="addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/entity/item/ItemEntity;)Z",at=@At("HEAD"),cancellable=true)
    private static void cplots$checkPickup(Container destination,ItemEntity item,CallbackInfoReturnable<Boolean> callback) {
        if (destination instanceof Hopper && !PlotInventoryRules.allows(item.level(),item,destination)) callback.setReturnValue(false);
    }
}
