package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.*;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.gametest.*;
import org.apache.commons.lang3.tuple.Pair;
import java.lang.reflect.*;
import java.util.*;

/** Uses the installed TaCZ jar through reflection, never a required compile/runtime dependency. */
@GameTestHolder("cplots_tacz") @PrefixGameTestTemplate(false)
public final class TaczProtectionGameTests {
    private static final String TEMPLATE="cplots_tacz";
    private static Class<?> type(String name) throws Exception { return Class.forName("com.tacz.guns."+name); }
    private static void field(Object target,String name,Object value) throws Exception {
        var field=target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target,value);
    }
    private static ModConfigSpec.BooleanValue config(String name) throws Exception {
        return (ModConfigSpec.BooleanValue)type("config.common.AmmoConfig").getField(name).get(null);
    }
    private static Projectile bullet(GameTestHelper h,Entity owner) throws Exception {
        h.assertTrue(ModList.get().isLoaded("tacz"),"TaCZ native fixture is not installed");
        Class<?> type=type("entity.EntityKineticBullet");
        var bullet=(Projectile)type.getConstructor(EntityType.class,Level.class).newInstance(type.getField("TYPE").get(null),h.getLevel());
        bullet.setOwner(owner); field(bullet,"ammoId",ResourceLocation.parse("tacz:9mm")); return bullet;
    }
    private static void impact(GameTestHelper h,Projectile bullet,BlockPos pos) throws Exception {
        bullet.setPos(Vec3.atCenterOf(pos.north()));
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var method=bullet.getClass().getDeclaredMethod("onHitBlock",BlockHitResult.class,Vec3.class,Vec3.class); method.setAccessible(true);
        method.invoke(bullet,hit,bullet.position(),hit.getLocation());
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void nativeGlassImpactHonorsProtectionAndAllowedCreativeControls(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        var shooter=PublicInteractionGameTests.actor(h,pos.north()); var profile=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,2,1));
        var setting=config("DESTROY_GLASS"); boolean before=setting.get(); setting.set(true);
        try {
            for(var glass:List.of(Blocks.GLASS,Blocks.RED_STAINED_GLASS,Blocks.TINTED_GLASS,Blocks.GLASS_PANE,Blocks.RED_STAINED_GLASS_PANE)) {
                level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),2); level.setBlock(pos,glass.defaultBlockState(),2);
                var denied=bullet(h,shooter); impact(h,denied,pos);
                h.assertTrue(level.getBlockState(pos).is(glass),"TaCZ broke protected "+glass);
                h.assertTrue(denied.isRemoved(),"Cancelled impact left a live bullet able to pass through preserved glass");
                impact(h,bullet(h,null),pos); h.assertTrue(level.getBlockState(pos).is(glass),"Unowned TaCZ bullet bypassed base protection");
                profile.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW;
                impact(h,bullet(h,shooter),pos); h.assertTrue(level.getBlockState(pos).isAir(),"Allowed TaCZ glass destruction blocked: "+glass);
                profile.getRuleSet().ruleSets[0]=RuleOverrideType.PREVENT;
            }
            level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState()); shooter.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            h.assertFalse(shooter.hasPermissions(2),"Creative fixture has OP"); impact(h,bullet(h,shooter),pos);
            h.assertTrue(level.getBlockState(pos).isAir(),"TaCZ creative override requires OP");
        } finally { setting.set(before); PublicInteractionGameTests.remove(profile); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void glassImpactUsesTenantOverridesPriorityAndGlobalRules(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        var owner=PublicInteractionGameTests.actor(h,pos.north()); var visitor=PublicInteractionGameTests.actor(h,pos.north(2));
        var team=RegionTeam.create("tacz_"+UUID.randomUUID(),owner,null);
        var rentPos=pos.west(2); level.setBlockAndUpdate(rentPos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent=(RentAcceptorBlockEntity)level.getBlockEntity(rentPos); rent.onLoad(); rent.fileKey=""; rent.refillRentTime(); rent.setResidentTeam(team);
        rent.regionRuleSetOverride.ruleSets[0]=RuleOverrideType.ALLOW; rent.markUpdated();
        var profile=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,2,1)); profile.setPriority(100); profile.setRentAcceptor(rent);
        var higher=PublicInteractionGameTests.profile(h,pos.east(3),new BlockPos(1,2,1)); higher.setOffset(new Location(level,-3,0,0)); higher.setPriority(200);
        var setting=config("DESTROY_GLASS"); boolean before=setting.get(); setting.set(true);
        try {
            level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState()); impact(h,bullet(h,owner),pos);
            h.assertTrue(level.getBlockState(pos).is(Blocks.GLASS),"Tenant override ignored higher-priority prevention");
            PublicInteractionGameTests.remove(higher); impact(h,bullet(h,visitor),pos);
            h.assertTrue(level.getBlockState(pos).is(Blocks.GLASS),"Visitor inherited tenant bullet override");
            impact(h,bullet(h,owner),pos); h.assertTrue(level.getBlockState(pos).isAir(),"Tenant breaking ALLOW ignored");
            profile.setGlobal(true); var far=pos.east(7); level.setBlockAndUpdate(far,Blocks.GLASS.defaultBlockState());
            impact(h,bullet(h,visitor),far); h.assertTrue(level.getBlockState(far).is(Blocks.GLASS),"Global breaking protection ignored");
            profile.setGlobal(false); impact(h,bullet(h,visitor),far); h.assertTrue(level.getBlockState(far).isAir(),"Unprotected glass destruction blocked");
        } finally { setting.set(before); PublicInteractionGameTests.remove(profile); PublicInteractionGameTests.remove(higher); rent.emptyRentTime(); team.delete(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void incendiaryAmmoChecksActualFireDestination(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var destination=pos.above();
        level.setBlockAndUpdate(pos,Blocks.NETHERRACK.defaultBlockState());
        var shooter=PublicInteractionGameTests.actor(h,pos.north()); var profile=PublicInteractionGameTests.profile(h,destination,new BlockPos(1,1,1));
        Arrays.fill(profile.getRuleSet().ruleSets,RuleOverrideType.OFF); profile.getRuleSet().ruleSets[1]=RuleOverrideType.PREVENT;
        var setting=config("IGNITE_BLOCK"); boolean before=setting.get(); setting.set(true);
        try {
            var blocked=bullet(h,shooter); field(blocked,"igniteBlock",true); impact(h,blocked,pos);
            h.assertTrue(level.getBlockState(destination).isAir(),"Incendiary ammo placed fire in protected adjacent air");
            profile.getRuleSet().ruleSets[1]=RuleOverrideType.ALLOW;
            var allowed=bullet(h,shooter); field(allowed,"igniteBlock",true); impact(h,allowed,pos);
            h.assertTrue(level.getBlockState(destination).is(Blocks.FIRE),"Allowed incendiary fire was blocked");
        } finally { setting.set(before); PublicInteractionGameTests.remove(profile); }
        h.succeed();
    }
    private static ICancellableEvent hurt(Projectile bullet,Entity target,LivingEntity attacker) throws Exception {
        var source=target.damageSources().generic();
        var event=(Event)type("api.event.common.EntityHurtByGunEvent$Pre").getConstructor(Entity.class,Entity.class,LivingEntity.class,
                ResourceLocation.class,ResourceLocation.class,float.class,Pair.class,boolean.class,float.class,LogicalSide.class)
                .newInstance(bullet,target,attacker,ResourceLocation.parse("tacz:glock_17"),ResourceLocation.parse("tacz:glock_17_display"),10F,Pair.of(source,source),false,1F,LogicalSide.SERVER);
        NeoForge.EVENT_BUS.post(event); return (ICancellableEvent)event;
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void bulletBlockInteractionsUseTheBlockUseRule(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var target=pos.east(2);
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos,Blocks.BELL.defaultBlockState()); level.setBlockAndUpdate(target,Blocks.TARGET.defaultBlockState());
        var shooter=PublicInteractionGameTests.actor(h,pos.north()); var profile=PublicInteractionGameTests.profile(h,pos,new BlockPos(3,2,1));
        profile.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW;
        try {
            impact(h,bullet(h,shooter),pos); impact(h,bullet(h,shooter),target);
            h.assertFalse(((net.minecraft.world.level.block.entity.BellBlockEntity)level.getBlockEntity(pos)).shaking,"TaCZ rang a use-protected bell");
            h.assertValueEqual(level.getBlockState(target).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER),0,"TaCZ powered a use-protected target");
            profile.getRuleSet().ruleSets[0]=RuleOverrideType.PREVENT; profile.getRuleSet().ruleSets[2]=RuleOverrideType.ALLOW;
            impact(h,bullet(h,shooter),pos); impact(h,bullet(h,shooter),target);
            h.assertTrue(((net.minecraft.world.level.block.entity.BellBlockEntity)level.getBlockEntity(pos)).shaking,"Breaking prevention blocked an allowed bell interaction");
            h.assertTrue(level.getBlockState(target).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER)>0,"Allowed target interaction blocked");
        } finally { PublicInteractionGameTests.remove(profile); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void gunDamageUsesEntityRulesAndBothPvpEndpoints(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        var shooter=PublicInteractionGameTests.actor(h,pos.west()); var victim=PublicInteractionGameTests.actor(h,pos);
        var cow=EntityType.COW.create(level); cow.setPos(Vec3.atCenterOf(pos));
        var frame=EntityType.ITEM_FRAME.create(level); frame.setPos(Vec3.atCenterOf(pos));
        var profile=PublicInteractionGameTests.profile(h,pos.west(),new BlockPos(3,3,1));
        try {
            h.assertTrue(hurt(bullet(h,shooter),cow,shooter).isCanceled(),"TaCZ ignored entity-damage PREVENT");
            h.assertTrue(hurt(bullet(h,shooter),frame,shooter).isCanceled(),"TaCZ ignored non-living entity protection");
            h.assertTrue(hurt(bullet(h,shooter),victim,shooter).isCanceled(),"TaCZ ignored PvP PREVENT");
            profile.getRuleSet().ruleSets[3]=RuleOverrideType.ALLOW;
            h.assertFalse(hurt(bullet(h,shooter),cow,shooter).isCanceled(),"Allowed entity damage blocked");
            profile.getRuleSet().ruleSets[5]=RuleOverrideType.ALLOW;
            h.assertFalse(hurt(bullet(h,shooter),victim,shooter).isCanceled(),"Allowed PvP blocked");
            victim.setPos(Vec3.atCenterOf(pos.east(6)));
            h.assertTrue(hurt(bullet(h,shooter),victim,shooter).isCanceled(),"TaCZ checked only shooter's PvP rule");
            profile.getRuleSet().ruleSets[3]=RuleOverrideType.PREVENT; shooter.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            h.assertFalse(hurt(bullet(h,shooter),cow,shooter).isCanceled(),"Creative entity override lost");
            h.assertTrue(hurt(bullet(h,shooter),victim,shooter).isCanceled(),"Creative bypassed PvP endpoint rules");
        } finally { PublicInteractionGameTests.remove(profile); cow.discard(); frame.discard(); }
        h.succeed();
    }
    private static Explosion explosion(GameTestHelper h,Entity owner,Projectile bullet,BlockPos center,Explosion.BlockInteraction interaction) throws Exception {
        return (Explosion)type("util.block.ProjectileExplosion").getConstructor(Level.class,Entity.class,Entity.class,
                net.minecraft.world.damagesource.DamageSource.class,ExplosionDamageCalculator.class,double.class,double.class,double.class,float.class,float.class,boolean.class,Explosion.BlockInteraction.class)
                .newInstance(h.getLevel(),owner,bullet,null,null,center.getX()+.5,center.getY()+.5,center.getZ()+.5,10F,3F,false,interaction);
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void taczExplosionsKeepProtectedBlocksEntitiesAndFireCells(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var allowed=pos.east(2);
        level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState()); level.setBlockAndUpdate(allowed,Blocks.GLASS.defaultBlockState());
        var shooter=PublicInteractionGameTests.actor(h,pos.north(4)); var profile=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,3,1));
        var cow=EntityType.COW.create(level); cow.setPos(Vec3.atCenterOf(pos.above())); level.addFreshEntity(cow); float health=cow.getHealth();
        var setting=config("EXPLOSIVE_AMMO_FIRE"); boolean before=setting.get(); setting.set(false);
        try {
            var explosion=explosion(h,shooter,bullet(h,shooter),pos.east(),Explosion.BlockInteraction.DESTROY);
            h.assertTrue(explosion.getIndirectSourceEntity()==shooter,"TaCZ explosion attribution differs from the shooter");
            explosion.explode();
            h.assertFalse(explosion.getToBlow().contains(pos),"TaCZ explosion retained protected block");
            h.assertTrue(explosion.getToBlow().contains(allowed),"Allowed TaCZ explosion block was filtered");
            h.assertValueEqual(cow.getHealth(),health,"TaCZ explosion damaged protected living entity");
            explosion.finalizeExplosion(false); h.assertTrue(level.getBlockState(pos).is(Blocks.GLASS),"TaCZ exploded protected glass");
            h.assertTrue(level.getBlockState(allowed).isAir(),"Allowed explosion did not destroy glass");
            PublicInteractionGameTests.remove(profile);
            var firePos=pos.above(5); var allowedFire=firePos.east(2);
            level.setBlockAndUpdate(firePos.below(),Blocks.NETHERRACK.defaultBlockState()); level.setBlockAndUpdate(allowedFire.below(),Blocks.NETHERRACK.defaultBlockState());
            var fireProfile=PublicInteractionGameTests.profile(h,firePos,new BlockPos(1,1,1));
            Arrays.fill(fireProfile.getRuleSet().ruleSets,RuleOverrideType.OFF); fireProfile.getRuleSet().ruleSets[1]=RuleOverrideType.PREVENT;
            setting.set(true); boolean allowedBurned=false;
            try {
                for(int i=0;i<60;i++) {
                    level.setBlockAndUpdate(firePos,Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(allowedFire,Blocks.AIR.defaultBlockState());
                    var fireExplosion=explosion(h,shooter,bullet(h,shooter),firePos,Explosion.BlockInteraction.KEEP);
                    fireExplosion.getToBlow().add(firePos); fireExplosion.getToBlow().add(allowedFire); fireExplosion.finalizeExplosion(false);
                    h.assertTrue(level.getBlockState(firePos).isAir(),"TaCZ explosion placed fire in protected air");
                    allowedBurned|=level.getBlockState(allowedFire).is(Blocks.FIRE);
                }
                h.assertTrue(allowedBurned,"Allowed explosion fire never ignited");
            } finally { PublicInteractionGameTests.remove(fireProfile); }
        } finally { setting.set(before); cow.discard(); PublicInteractionGameTests.remove(profile); }
        h.succeed();
    }
}
