package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType;
import com.ashley.cplots.api.util.helper.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.items.VanillaInventoryCodeHooks;
import java.util.*;

@GameTestHolder("cplots_fourteenth_review") @PrefixGameTestTemplate(false)
public final class FourteenthReviewGameTests {
    private static final String TEMPLATE="cplots_fourteenth_review";
    private static boolean push(ServerLevel level,HopperBlockEntity hopper) throws Exception {
        var method=HopperBlockEntity.class.getDeclaredMethod("ejectItems",net.minecraft.world.level.Level.class,BlockPos.class,HopperBlockEntity.class);
        method.setAccessible(true); return (Boolean)method.invoke(null,level,hopper.getBlockPos(),hopper);
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void forcedCrouchCannotOpenChestButShiftCanPlaceOutside(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity)level.getBlockEntity(pos)).setItem(0,new ItemStack(Items.DIAMOND,10));
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,2,1));
        var player=PublicInteractionGameTests.actor(h,pos.north(2));
        player.setPos(Vec3.atBottomCenterOf(pos.north(2)));
        level.setBlockAndUpdate(player.blockPosition().above(),Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP));
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COBBLESTONE,4));
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.EAST,pos,false);
        try {
            player.setPose(Pose.CROUCHING); player.setShiftKeyDown(false);
            h.assertTrue(player.isCrouching() && !player.isSecondaryUseActive(),"Forced pose fixture incorrect");
            player.gameMode.useItemOn(player,level,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            h.assertFalse(player.containerMenu instanceof ChestMenu,"Low ceiling opened protected chest");
            h.assertValueEqual(((ChestBlockEntity)level.getBlockEntity(pos)).getItem(0).getCount(),10,"Denied click changed stock");
            player.setShiftKeyDown(true); player.setPose(Pose.STANDING);
            var event=new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,hit);
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.TRUE); NeoForge.EVENT_BUS.post(event);
            h.assertFalse(event.isCanceled(),"Placement-only Shift click canceled");
            h.assertTrue(event.getUseBlock().isFalse(),"Placement-only click can still open block");
            player.gameMode.useItemOn(player,level,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            h.assertTrue(level.getBlockState(pos.east()).is(Blocks.COBBLESTONE),"Shift placement outside plot failed");
            h.assertFalse(player.containerMenu instanceof ChestMenu,"Shift placement opened protected chest");
            p.getRuleSet().ruleSets[2]=RuleOverrideType.ALLOW; player.setShiftKeyDown(false);
            player.gameMode.useItemOn(player,level,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            h.assertTrue(player.containerMenu instanceof ChestMenu,"Allowed chest does not open"); player.closeContainer();
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void hopperPullChecksCapabilitiesAndAllowsInternalAutomation(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(pos.below(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST));
        var chest=(ChestBlockEntity)level.getBlockEntity(pos); chest.setItem(0,new ItemStack(Items.DIAMOND,10));
        var hopper=(HopperBlockEntity)level.getBlockEntity(pos.below());
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1));
        try {
            h.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK,pos,Direction.DOWN)!=null,"Capability path absent");
            VanillaInventoryCodeHooks.extractHook(level,hopper);
            h.assertFalse(HopperBlockEntity.suckInItems(level,hopper),"Outside hopper extracted protected item");
            h.assertValueEqual(chest.getItem(0).getCount(),10,"Denied pull changed source"); h.assertTrue(hopper.isEmpty(),"Denied pull changed destination");
            p.setOffset(new Location(level,0,-1,0)); p.setSize(new Location(level,1,2,1));
            h.assertTrue(HopperBlockEntity.suckInItems(level,hopper),"Internal protected-plot automation failed");
            h.assertValueEqual(chest.getItem(0).getCount(),9,"Internal pull did not debit source");
            p.setOffset(new Location(level,0,0,0)); p.setSize(new Location(level,1,1,1)); p.getRuleSet().ruleSets[2]=RuleOverrideType.ALLOW;
            h.assertTrue(HopperBlockEntity.suckInItems(level,hopper),"Explicit ALLOW cross-border pull blocked");
            h.assertValueEqual(chest.getItem(0).getCount(),8,"Allowed pull did not debit source");
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void hopperPushProtectsBothEndpoints(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var target=pos.east();
        level.setBlockAndUpdate(pos,Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST));
        level.setBlockAndUpdate(target,Blocks.CHEST.defaultBlockState());
        var hopper=(HopperBlockEntity)level.getBlockEntity(pos); hopper.setItem(0,new ItemStack(Items.DIAMOND,10));
        var chest=(ChestBlockEntity)level.getBlockEntity(target);
        var p=PublicInteractionGameTests.profile(h,target,new BlockPos(1,1,1));
        try {
            h.assertFalse(VanillaInventoryCodeHooks.insertHook(hopper),"Capability insert crossed destination protection");
            h.assertFalse(push(level,hopper),"Native push crossed destination protection");
            h.assertTrue(chest.isEmpty() && hopper.getItem(0).getCount()==10,"Denied push changed inventories");
            p.setOffset(new Location(level,-1,0,0)); // Protect source instead of destination.
            h.assertFalse(push(level,hopper),"Native push leaked protected source items");
            p.setSize(new Location(level,2,1,1));
            h.assertTrue(push(level,hopper),"Internal push blocked");
            h.assertTrue(chest.getItem(0).is(Items.DIAMOND) && hopper.getItem(0).getCount()==9,"Internal push incorrect");
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void hopperMinecartAndDroppedItemsRespectBoundaries(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState()); var chest=(ChestBlockEntity)level.getBlockEntity(pos);
        chest.setItem(0,new ItemStack(Items.DIAMOND,10));
        var cart=new MinecartHopper(EntityType.HOPPER_MINECART,level); cart.setPos(Vec3.atBottomCenterOf(pos.below()));
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1));
        var item=new ItemEntity(level,pos.getX()+0.5,pos.getY()+0.2,pos.getZ()+0.5,new ItemStack(Items.EMERALD,3));
        try {
            h.assertFalse(HopperBlockEntity.suckInItems(level,cart),"Minecart extracted protected chest");
            h.assertFalse(HopperBlockEntity.addItem(cart,item),"Minecart collected protected dropped stack");
            h.assertTrue(cart.isEmpty() && item.getItem().getCount()==3 && !item.isRemoved(),"Denied cart transfer changed items");
            p.setOffset(new Location(level,0,-1,0)); p.setSize(new Location(level,1,2,1));
            h.assertTrue(HopperBlockEntity.suckInItems(level,cart),"Internal cart cannot extract");
            h.assertValueEqual(chest.getItem(0).getCount(),9,"Internal cart source incorrect");
            h.assertTrue(HopperBlockEntity.addItem(cart,item) && item.isRemoved(),"Internal cart cannot collect dropped items");
        } finally { PublicInteractionGameTests.remove(p); cart.discard(); item.discard(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void doubleChestCannotExposeItsProtectedHalf(GameTestHelper h) {
        var level=h.getLevel(); var left=h.absolutePos(new BlockPos(3,3,3));
        var state=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH).setValue(ChestBlock.TYPE,ChestType.LEFT);
        var right=left.relative(ChestBlock.getConnectedDirection(state));
        level.setBlock(left,state,2); level.setBlock(right,state.setValue(ChestBlock.TYPE,ChestType.RIGHT),2);
        level.setBlockAndUpdate(left.below(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.NORTH));
        var stock=(ChestBlockEntity)level.getBlockEntity(right); stock.setItem(0,new ItemStack(Items.DIAMOND,10));
        var hopper=(HopperBlockEntity)level.getBlockEntity(left.below());
        var p=PublicInteractionGameTests.profile(h,right,new BlockPos(1,1,1));
        try {
            h.assertFalse(HopperBlockEntity.suckInItems(level,hopper),"Unprotected double-chest half leaked protected stock");
            h.assertTrue(hopper.isEmpty() && stock.getItem(0).getCount()==10,"Double chest denial changed inventory");
            p.getRuleSet().ruleSets[2]=RuleOverrideType.ALLOW;
            h.assertTrue(HopperBlockEntity.suckInItems(level,hopper),"Allowed double chest extraction failed");
            h.assertValueEqual(stock.getItem(0).getCount(),9,"Control did not extract from protected half");
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void farmlandAndCropProtectionApplyToPlayersAndMobs(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,2,1)); var player=PublicInteractionGameTests.actor(h,pos.above());
        var cow=new Cow(EntityType.COW,level);
        try {
            level.setBlockAndUpdate(pos,Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7)); level.setBlockAndUpdate(pos.above(),Blocks.WHEAT.defaultBlockState());
            Blocks.FARMLAND.fallOn(level,level.getBlockState(pos),pos,player,2.0F);
            h.assertTrue(level.getBlockState(pos).is(Blocks.FARMLAND) && level.getBlockState(pos.above()).is(Blocks.WHEAT),"Player trampled protected farmland/crop");
            Blocks.FARMLAND.fallOn(level,level.getBlockState(pos),pos,cow,2.0F);
            h.assertTrue(level.getBlockState(pos).is(Blocks.FARMLAND),"Mob trampled protected farmland");
            p.setOffset(new Location(level,0,1,0)); p.setSize(new Location(level,1,1,1));
            Blocks.FARMLAND.fallOn(level,level.getBlockState(pos),pos,player,2.0F);
            h.assertTrue(level.getBlockState(pos).is(Blocks.FARMLAND),"Unprotected soil destroyed protected crop above");
            p.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW;
            Blocks.FARMLAND.fallOn(level,level.getBlockState(pos),pos,player,2.0F);
            h.assertTrue(level.getBlockState(pos).is(Blocks.DIRT),"Allowed trample blocked");
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void creativeCanTrampleWithoutOpButSurvivalCannot(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        level.setBlockAndUpdate(pos,Blocks.FARMLAND.defaultBlockState());
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1)); var player=PublicInteractionGameTests.actor(h,pos.above());
        try {
            Blocks.FARMLAND.fallOn(level,level.getBlockState(pos),pos,player,2.0F);
            h.assertTrue(level.getBlockState(pos).is(Blocks.FARMLAND),"Survival visitor bypassed protection");
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
            h.assertFalse(player.hasPermissions(2),"Creative fixture unexpectedly has OP");
            h.assertTrue(com.ashley.cplots.packet.PacketAccess.isAdministrator(player),"Creative override requires OP");
            Blocks.FARMLAND.fallOn(level,level.getBlockState(pos),pos,player,2.0F);
            h.assertTrue(level.getBlockState(pos).is(Blocks.DIRT),"Creative override lost");
        } finally { PublicInteractionGameTests.remove(p); }
        h.succeed();
    }
    private static PotionContents mixedEffects() {
        return PotionContents.EMPTY.withEffectAdded(new MobEffectInstance(MobEffects.POISON,200))
                .withEffectAdded(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,200))
                .withEffectAdded(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,200));
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void nonFluidDispenserShearingRemainsAvailable(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var target=pos.east();
        level.setBlockAndUpdate(pos,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
        var sheep=new net.minecraft.world.entity.animal.Sheep(EntityType.SHEEP,level); sheep.setNoAi(true); sheep.setNoGravity(true); sheep.setPos(Vec3.atBottomCenterOf(target));
        h.assertTrue(level.addFreshEntity(sheep),"Could not spawn sheep");
        var p=PublicInteractionGameTests.profile(h,target,new BlockPos(1,2,1));
        try {
            var dispenser=(DispenserBlockEntity)level.getBlockEntity(pos); dispenser.clearContent(); dispenser.setItem(0,new ItemStack(Items.SHEARS));
            var method=DispenserBlock.class.getDeclaredMethod("dispenseFrom",ServerLevel.class,net.minecraft.world.level.block.state.BlockState.class,BlockPos.class);
            method.setAccessible(true); method.invoke(Blocks.DISPENSER,level,level.getBlockState(pos),pos);
            h.assertTrue(sheep.isSheared(),"Non-fluid dispenser behavior changed");
        } finally { PublicInteractionGameTests.remove(p); sheep.discard(); }
        h.succeed();
    }
    private static void splash(ServerLevel level,Entity owner,Vec3 pos,PotionContents contents) throws Exception {
        var potion=new ThrownPotion(EntityType.POTION,level); potion.setOwner(owner); potion.setPos(pos);
        var stack=new ItemStack(Items.SPLASH_POTION); stack.set(DataComponents.POTION_CONTENTS,contents); potion.setItem(stack);
        var hit=new BlockHitResult(pos,Direction.UP,BlockPos.containing(pos).below(),false);
        if(EventHooks.onProjectileImpact(potion,hit)) throw new AssertionError("Ground impact canceled wholesale");
        var method=ThrownPotion.class.getDeclaredMethod("onHit",HitResult.class); method.setAccessible(true); method.invoke(potion,hit);
    }
    private static PotionContents instantProbe() {
        // A declared harmful instant effect that bypasses DamageSource proves call-site protection.
        var effect=new MobEffect(MobEffectCategory.HARMFUL,0) {
            @Override public boolean isInstantenous() { return true; }
            @Override public void applyInstantenousEffect(Entity source,Entity owner,LivingEntity target,int amplifier,double intensity) { target.setHealth(target.getHealth()-2); }
        };
        return PotionContents.EMPTY.withEffectAdded(new MobEffectInstance(Holder.direct(effect),1));
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void splashEffectsCheckEachVictimAndPreserveBeneficialEffects(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        var base=PublicInteractionGameTests.profile(h,pos.offset(-2,-1,-2),new BlockPos(6,4,6)); base.getRuleSet().ruleSets[5]=RuleOverrideType.ALLOW;
        var protectedCell=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,3,1));
        var attacker=PublicInteractionGameTests.actor(h,pos.north()); var denied=PublicInteractionGameTests.actor(h,pos); var allowed=PublicInteractionGameTests.actor(h,pos.east());
        level.addNewPlayer(denied); level.addNewPlayer(allowed);
        try {
            splash(level,attacker,denied.position(),mixedEffects());
            h.assertFalse(denied.hasEffect(MobEffects.POISON) || denied.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Denied victim received harmful splash");
            h.assertTrue(denied.hasEffect(MobEffects.MOVEMENT_SPEED),"Beneficial splash blocked");
            h.assertTrue(allowed.hasEffect(MobEffects.POISON) && allowed.hasEffect(MobEffects.MOVEMENT_SPEED),"Allowed nearby victim did not receive effects");
            float deniedHealth=denied.getHealth(), allowedHealth=allowed.getHealth();
            splash(level,attacker,denied.position(),instantProbe());
            h.assertTrue(denied.getHealth()==deniedHealth && allowed.getHealth()==allowedHealth-2,"Instant splash did not enforce per-target PvP");
        } finally { PublicInteractionGameTests.remove(base); PublicInteractionGameTests.remove(protectedCell); denied.discard(); allowed.discard(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void lingeringEffectsRecheckCurrentRulesAndAllowBeneficialEffects(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        var p=PublicInteractionGameTests.profile(h,pos.offset(-2,-1,-2),new BlockPos(6,4,6));
        var attacker=PublicInteractionGameTests.actor(h,pos.north()); var victim=PublicInteractionGameTests.actor(h,pos); level.addNewPlayer(victim);
        var cloud=new AreaEffectCloud(level,victim.getX(),victim.getY(),victim.getZ()); cloud.setOwner(attacker);
        cloud.setWaitTime(0); cloud.setDuration(200); cloud.setRadius(3); cloud.setRadiusOnUse(0); cloud.setDurationOnUse(0);
        cloud.setPotionContents(mixedEffects());
        try {
            cloud.tickCount=5; cloud.tick();
            h.assertFalse(victim.hasEffect(MobEffects.POISON),"Lingering cloud poisoned protected player");
            h.assertTrue(victim.hasEffect(MobEffects.MOVEMENT_SPEED),"Lingering beneficial effect blocked");
            cloud.setPotionContents(instantProbe()); float health=victim.getHealth(); cloud.tickCount=30; cloud.tick();
            h.assertTrue(victim.getHealth()==health,"Instant lingering effect bypassed protection");
            p.getRuleSet().ruleSets[5]=RuleOverrideType.ALLOW; cloud.tickCount=60; cloud.tick();
            h.assertTrue(victim.getHealth()==health-2,"Cloud failed to recheck changed ALLOW rule");
            cloud.setPotionContents(mixedEffects()); cloud.tickCount=90; cloud.tick();
            h.assertTrue(victim.hasEffect(MobEffects.POISON),"Allowed lingering poison blocked");
        } finally { PublicInteractionGameTests.remove(p); victim.discard(); cloud.discard(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void harmfulEffectsRespectBothPvpEndpointsAndEntityDamage(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,3,1)); p.getRuleSet().ruleSets[5]=RuleOverrideType.ALLOW;
        var attacker=PublicInteractionGameTests.actor(h,pos.north()); var victim=PublicInteractionGameTests.actor(h,pos);
        var cow=new Cow(EntityType.COW,level); cow.setPos(victim.position()); level.addFreshEntity(cow); level.addNewPlayer(victim);
        try {
            h.assertFalse(victim.addEffect(new MobEffectInstance(MobEffects.POISON,200),attacker),"Undefined attacker endpoint allowed harmful effect");
            h.assertFalse(cow.addEffect(new MobEffectInstance(MobEffects.POISON,200),attacker),"Entity damage protection ignored harmful effect");
            h.assertTrue(victim.addEffect(new MobEffectInstance(MobEffects.POISON,200),victim),"Self effect blocked by PvP rule"); victim.removeAllEffects();
            h.assertTrue(victim.addEffect(new MobEffectInstance(MobEffects.POISON,200),cow),"Unowned/mob effect behavior changed"); victim.removeAllEffects();
            p.setOffset(new Location(level,0,0,-1)); p.setSize(new Location(level,1,3,1));
            h.assertFalse(victim.addEffect(new MobEffectInstance(MobEffects.POISON,200),attacker),"Undefined victim endpoint allowed harmful effect");
        } finally { PublicInteractionGameTests.remove(p); victim.discard(); cow.discard(); }
        h.succeed();
    }
}
