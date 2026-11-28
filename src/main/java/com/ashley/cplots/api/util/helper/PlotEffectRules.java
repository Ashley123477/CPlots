package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.Location;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/** The target's actual effect application is authoritative, including area-effect clouds. */
public final class PlotEffectRules {
    private PlotEffectRules() { }
    public static boolean allows(Entity source, LivingEntity target, MobEffect effect) {
        if (target.level().isClientSide || effect.getCategory()!=MobEffectCategory.HARMFUL) return true;
        Entity owner = source instanceof Projectile projectile ? projectile.getOwner()
                : source instanceof AreaEffectCloud cloud ? cloud.getOwner() : source;
        if (owner == target) return true;
        if (owner == null) {
            // Ownerless splash/lingering potions (dispensers): an anonymous attacker, as for ownerless blasts.
            if (!(source instanceof Projectile || source instanceof AreaEffectCloud)) return true;
            return target instanceof Player victim
                    ? RegionHelper.resolveRule(new Location(victim), victim, 5) == com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.ALLOW
                    : !RegionHelper.handleEventCancellation(null,target.level(),null,new Location(target),3);
        }
        if (!(owner instanceof Player player)) return true;
        return target instanceof Player ? RegionHelper.allowsPvp(player,target)
                : !RegionHelper.handleEventCancellation(null,target.level(),player,new Location(target),3);
    }
}
