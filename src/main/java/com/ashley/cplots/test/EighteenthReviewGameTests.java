package com.ashley.cplots.test;

import com.ashley.cplots.mixin.CPlotsMixinPlugin;
import com.ashley.cplots.api.util.helper.PlotDeployerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cplots_eighteenth_review") @PrefixGameTestTemplate(false)
public final class EighteenthReviewGameTests {
    @GameTest(templateNamespace="cplots_eighteenth_review",template="test_empty")
    public static void ceconomyIsTheOnlyRequiredGameplayMod(GameTestHelper h) {
        var required=new HashSet<String>();
        for(var dependency:ModList.get().getModContainerById("cplots").orElseThrow().getModInfo().getDependencies())
            if(dependency.getType()==IModInfo.DependencyType.REQUIRED) required.add(dependency.getModId());
        h.assertValueEqual(required,Set.of("minecraft","neoforge","ceconomy"),"Optional integrations became required dependencies");
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_eighteenth_review",template="test_empty")
    public static void taczMixinsAreGatedAndBridgeLoadsWithoutTacz(GameTestHelper h) throws Exception {
        boolean present=ModList.get().isLoaded("tacz"); var plugin=new CPlotsMixinPlugin();
        for(String name:List.of("TaczBulletMixin","TaczExplosionFireMixin"))
            h.assertValueEqual(plugin.shouldApplyMixin("unused","com.ashley.cplots.mixin."+name),present,"TaCZ mixin gate differs from installed mods");
        Class.forName("com.ashley.cplots.compat.TaczProtection");
        if(!present) {
            boolean absent=false;
            try { Class.forName("com.tacz.guns.entity.EntityKineticBullet"); } catch(ClassNotFoundException expected) { absent=true; }
            h.assertTrue(absent,"Absent-mod test unexpectedly has TaCZ classes");
        }
        h.succeed();
    }

    private static final String T="cplots_eighteenth_review";
    @GameTest(templateNamespace=T,template="test_empty")
    public static void ownerlessBlastsAndProjectilesSparePlayersOutsidePvp(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var server=level.getServer();
        var oldDifficulty=level.getDifficulty(); server.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL); player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,2,1));
        var tnt=new net.minecraft.world.entity.item.PrimedTnt(level,pos.getX(),pos.getY(),pos.getZ(),null);
        var arrow=new net.minecraft.world.entity.projectile.Arrow(net.minecraft.world.entity.EntityType.ARROW,level);
        try {
            for (var safety:List.of(com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.PREVENT,com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.OFF)) {
                p.getRuleSet().ruleSets[5]=safety; player.setHealth(player.getMaxHealth());
                player.hurt(level.damageSources().explosion(null,null),6);
                player.hurt(level.damageSources().explosion(tnt,null),6);
                player.hurt(level.damageSources().arrow(arrow,null),6);
                h.assertValueEqual(player.getHealth(),player.getMaxHealth(),"Ownerless damage hurt a player with PvP "+safety);
            }
            p.getRuleSet().ruleSets[5]=com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.ALLOW;
            player.hurt(level.damageSources().explosion(tnt,null),6);
            h.assertTrue(player.getHealth()<player.getMaxHealth(),"Ownerless TNT no longer hurts players in a PvP zone");
        } finally { PublicInteractionGameTests.remove(p); server.setDifficulty(oldDifficulty,true); }
        h.succeed();
    }
    @GameTest(templateNamespace=T,template="test_empty")
    public static void dispensersCannotPutTntFireOrMobsIntoProtectedPlots(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,3,3)); var target=pos.east();
        level.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING,net.minecraft.core.Direction.EAST));
        level.setBlockAndUpdate(target.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var p=PublicInteractionGameTests.profile(h,target,new BlockPos(1,2,1));
        var box=new net.minecraft.world.phys.AABB(target).inflate(2);
        var method=net.minecraft.world.level.block.DispenserBlock.class.getDeclaredMethod("dispenseFrom",net.minecraft.server.level.ServerLevel.class,net.minecraft.world.level.block.state.BlockState.class,BlockPos.class);
        method.setAccessible(true);
        try {
            for (var item:List.of(net.minecraft.world.item.Items.TNT,net.minecraft.world.item.Items.FLINT_AND_STEEL,net.minecraft.world.item.Items.ZOMBIE_SPAWN_EGG)) {
                var dispenser=(net.minecraft.world.level.block.entity.DispenserBlockEntity)level.getBlockEntity(pos); dispenser.clearContent(); dispenser.setItem(0,new net.minecraft.world.item.ItemStack(item));
                method.invoke(net.minecraft.world.level.block.Blocks.DISPENSER,level,level.getBlockState(pos),pos);
                h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,box,e->!(e instanceof net.minecraft.world.entity.player.Player)).isEmpty(),item+" spawned an entity in a protected plot");
                h.assertTrue(level.getBlockState(target).isAir(),item+" changed a protected block");
                h.assertTrue(dispenser.getItem(0).is(item),item+" was consumed");
            }
            p.getRuleSet().ruleSets[1]=com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.ALLOW;
            var dispenser=(net.minecraft.world.level.block.entity.DispenserBlockEntity)level.getBlockEntity(pos); dispenser.clearContent(); dispenser.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TNT));
            method.invoke(net.minecraft.world.level.block.Blocks.DISPENSER,level,level.getBlockState(pos),pos);
            var primed=level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class,box);
            h.assertFalse(primed.isEmpty(),"Allowed placement no longer dispenses TNT");
            primed.forEach(net.minecraft.world.entity.Entity::discard);
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace=T,template="test_empty")
    public static void deployersCannotReachIntoPlotsFromOutside(GameTestHelper h) {
        var level=h.getLevel(); var deployerPos=h.absolutePos(new BlockPos(1,3,3)); var target=deployerPos.east(2);
        var fake=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        fake.setYRot(-90); fake.setXRot(0); // facing east, as Create orients the deployer fake player
        fake.setPos(net.minecraft.world.phys.Vec3.atCenterOf(deployerPos).add(1.5+1/64.0,0,0));
        var loc=new com.ashley.cplots.api.Location(level,target);
        var p=PublicInteractionGameTests.profile(h,target,new BlockPos(1,1,1));
        try {
            for (int rule:new int[]{1,2,4}) h.assertFalse(PlotDeployerRules.allows(fake,loc,rule),"Outside deployer reached into a plot, rule "+rule);
            PublicInteractionGameTests.remove(p);
            p=PublicInteractionGameTests.profile(h,deployerPos,new BlockPos(3,1,1));
            for (int rule:new int[]{1,2,4}) h.assertTrue(PlotDeployerRules.allows(fake,loc,rule),"Deployer inside its own plot was blocked, rule "+rule);
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace=T,template="test_empty")
    public static void petsBlastPushAndPotionCloudsFollowPvpRules(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,3,2)); var server=level.getServer();
        var oldDifficulty=level.getDifficulty(); server.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        var victim=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL); victim.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
        // A pet finds its owner through the level, so the owner must be a real player in it.
        var owner=PublicInteractionGameTests.actor(h,pos.east()); level.addNewPlayer(owner);
        var p=PublicInteractionGameTests.profile(h,pos.offset(-2,0,-2),new BlockPos(5,3,5));
        var wolf=h.spawn(net.minecraft.world.entity.EntityType.WOLF,new BlockPos(1,3,1)); wolf.tame(owner);
        try {
            victim.hurt(level.damageSources().mobAttack(wolf),4);
            h.assertValueEqual(victim.getHealth(),victim.getMaxHealth(),"A tamed wolf bypassed PvP protection");
            // (A fresh ServerPlayer is spawn-invulnerable, so check self-harm on a plain player.)
            var self=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL); self.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.north()));
            self.hurt(level.damageSources().playerAttack(self),2);
            h.assertTrue(self.getHealth()<self.getMaxHealth(),"Self-inflicted damage was blocked as PvP");
            victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            level.explode(null,pos.getX()+1.5,pos.getY()+0.5,pos.getZ()+0.5,2f,net.minecraft.world.level.Level.ExplosionInteraction.NONE);
            h.assertValueEqual(victim.getHealth(),victim.getMaxHealth(),"Ownerless blast hurt a protected player");
            h.assertTrue(victim.getDeltaMovement().lengthSqr()<1e-6,"Ownerless blast still pushed a protected player");
            var cloud=new net.minecraft.world.entity.AreaEffectCloud(level,pos.getX(),pos.getY(),pos.getZ());
            var poison=net.minecraft.world.effect.MobEffects.POISON.value();
            h.assertFalse(com.ashley.cplots.api.util.helper.PlotEffectRules.allows(cloud,victim,poison),"Ownerless poison cloud affected a protected player");
            p.getRuleSet().ruleSets[5]=com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.ALLOW;
            h.assertTrue(com.ashley.cplots.api.util.helper.PlotEffectRules.allows(cloud,victim,poison),"Ownerless poison cloud blocked in a PvP zone");
            victim.hurt(level.damageSources().mobAttack(wolf),4);
            h.assertTrue(victim.getHealth()<victim.getMaxHealth(),"Tamed wolf cannot fight where PvP is allowed");
        } finally { PublicInteractionGameTests.remove(p); wolf.discard(); level.removePlayerImmediately(owner,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); server.setDifficulty(oldDifficulty,true); }
        h.succeed();
    }
    @GameTest(templateNamespace=T,template="test_empty")
    public static void ownerlessShotsAreGuardedAndPistonsWorkInsideTheirPlot(GameTestHelper h) {
        var level=h.getLevel(); var events=new com.ashley.cplots.event.RegionProtectorEvents();
        var potPos=h.absolutePos(new BlockPos(3,3,3));
        level.setBlockAndUpdate(potPos,net.minecraft.world.level.block.Blocks.DECORATED_POT.defaultBlockState());
        var p=PublicInteractionGameTests.profile(h,potPos,new BlockPos(1,2,1));
        var arrow=new net.minecraft.world.entity.projectile.Arrow(net.minecraft.world.entity.EntityType.ARROW,level);
        arrow.setPos(net.minecraft.world.phys.Vec3.atCenterOf(potPos.west())); level.addFreshEntity(arrow);
        var potHit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(potPos),net.minecraft.core.Direction.WEST,potPos,false);
        var impact=new net.neoforged.neoforge.event.entity.ProjectileImpactEvent(arrow,potHit);
        events.checkProjectileBlockHit(impact);
        h.assertTrue(impact.isCanceled() && arrow.isRemoved(),"Ownerless arrow could break a protected decorated pot");
        var frame=new net.minecraft.world.entity.decoration.ItemFrame(level,potPos.above(),net.minecraft.core.Direction.WEST);
        var arrow2=new net.minecraft.world.entity.projectile.Arrow(net.minecraft.world.entity.EntityType.ARROW,level);
        var frameHit=new net.neoforged.neoforge.event.entity.ProjectileImpactEvent(arrow2,new net.minecraft.world.phys.EntityHitResult(frame));
        events.checkNonPlayerProjectileImpact(frameHit);
        h.assertTrue(frameHit.isCanceled(),"Ownerless arrow could break a protected item frame");
        PublicInteractionGameTests.remove(p);
        // A piston inside a fully protected plot may still move blocks within that plot.
        var piston=h.absolutePos(new BlockPos(0,3,1));
        var plot=PublicInteractionGameTests.profile(h,piston,new BlockPos(3,1,1));
        level.setBlockAndUpdate(piston.east(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(piston,net.minecraft.world.level.block.Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,net.minecraft.core.Direction.EAST));
        level.setBlockAndUpdate(piston.below(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(5,()->{
            try { h.assertTrue(level.getBlockState(piston.east(2)).is(net.minecraft.world.level.block.Blocks.STONE),"A piston could not push within its own plot"); }
            finally { PublicInteractionGameTests.remove(plot); }
            h.succeed();
        });
    }
}
