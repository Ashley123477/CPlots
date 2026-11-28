package com.ashley.cplots.mixin;

import com.ashley.cplots.compat.TaczProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** TaCZ incendiary ammo places fire directly in the cell adjacent to its impact. */
@Pseudo
@Mixin(targets="com.tacz.guns.entity.EntityKineticBullet",remap=false)
public abstract class TaczBulletMixin extends Projectile {
    protected TaczBulletMixin(EntityType<? extends Projectile> type,Level level) { super(type,level); }
    @Redirect(method="onHitBlock",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),remap=false)
    private boolean cplots$guardIncendiary(Level level,BlockPos pos,BlockState state,int flags) {
        return TaczProtection.allowsPlacement(this,level,pos) && level.setBlock(pos,state,flags);
    }
}
