package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotDispenserRules;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(DispenserBlock.class)
public abstract class DispenserBlockMixin {
    @Redirect(method="dispenseFrom", at=@At(value="INVOKE", target="Lnet/minecraft/core/dispenser/DispenseItemBehavior;dispense(Lnet/minecraft/core/dispenser/BlockSource;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack cplots$guardFluidBehavior(DispenseItemBehavior behavior, BlockSource source, ItemStack stack) {
        return PlotDispenserRules.allows(source,stack) ? behavior.dispense(source,stack) : stack;
    }
}
