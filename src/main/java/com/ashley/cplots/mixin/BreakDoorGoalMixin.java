package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PlotMobGriefRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(BreakDoorGoal.class)
public abstract class BreakDoorGoalMixin extends DoorInteractGoal {
    protected BreakDoorGoalMixin(Mob mob) { super(mob); }
    @Inject(method="canContinueToUse",at=@At("HEAD"),cancellable=true)
    private void cplots$recheckDoor(CallbackInfoReturnable<Boolean> cir) {
        if(!PlotMobGriefRules.allows(mob,doorPos,mob.level().getBlockState(doorPos))) cir.setReturnValue(false);
    }
    // canUse posts NeoForge's destroy event once. A door may become protected during the 240-tick goal.
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void cplots$guardDoorMutation(CallbackInfo ci) {
        if(!PlotMobGriefRules.allows(mob,doorPos,mob.level().getBlockState(doorPos))) {
            mob.level().destroyBlockProgress(mob.getId(),doorPos,-1);
            ci.cancel();
        }
    }
}
