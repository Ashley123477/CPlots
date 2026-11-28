package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotEffectRules;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ThrownPotion.class)
public abstract class ThrownPotionMixin {
    @Redirect(method="applySplash",at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffect;applyInstantenousEffect(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;ID)V"))
    private void cplots$checkInstantSplash(MobEffect effect,Entity source,Entity owner,LivingEntity target,int amplifier,double intensity) {
        if (PlotEffectRules.allows(owner,target,effect)) effect.applyInstantenousEffect(source,owner,target,amplifier,intensity);
    }
}
