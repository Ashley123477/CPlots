package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.*;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.compat.EconomyPlots;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.block.entity.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

/** One sequential integration scenario so maintenance and restart operations cannot race other tests. */
@GameTestHolder("cplots_ledger") @PrefixGameTestTemplate(false)
public final class PersistentPlotGameTests {
    public static final String RESTART_REGION=PlotLedger.key("minecraft:the_nether",24000,100,24000);
    public static final String RESTART_LEASE=PlotLedger.key("minecraft:the_nether",24001,100,24000);
    @GameTest(templateNamespace="cplots_ledger",template="test_empty",timeoutTicks=200)
    public static void persistentProtectionRentPvpAndEconomy(GameTestHelper h) {
        PersistentPlots.pause(false);
        var level=h.getLevel(); var server=level.getServer();
        BlockPos origin=new BlockPos(1,1,1), rentPos=origin.north();
        h.setBlock(origin,BlockRegistry.REGION_PROTECTOR.get()); h.setBlock(rentPos,BlockRegistry.RENT_ACCEPTOR.get());
        var protector=(RegionProtectorBlockEntity)h.getBlockEntity(origin);
        var rent=(RentAcceptorBlockEntity)h.getBlockEntity(rentPos);
        rent.onLoad(); protector.onLoad();
        protector.profile.setType(RegionProfile.Type.COMMERCIAL);
        protector.profile.setOffset(new Location(level,1,0,0)); protector.profile.setSize(new Location(level,3,1,1));
        for(int i=0;i<3;i++) protector.profile.getRuleSet().ruleSets[i]=RegionRuleSet.RuleOverrideType.PREVENT;
        protector.profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.ALLOW;
        protector.markUpdated(); protector.checkForRentAcceptors();
        var owner=h.makeMockPlayer(GameType.SURVIVAL); var member=h.makeMockPlayer(GameType.SURVIVAL);
        var ally=h.makeMockPlayer(GameType.SURVIVAL); var nextOwner=h.makeMockPlayer(GameType.SURVIVAL);
        var team=RegionTeam.create("ledger_owner_"+UUID.randomUUID(),owner,null); team.addMember(member); team.ally(ally);
        var next=RegionTeam.create("ledger_next_"+UUID.randomUUID(),nextOwner,null);
        rent.rentType="Commercial"; rent.maxRentHours=1;
        for(int i=0;i<3;i++) rent.regionRuleSetOverride.ruleSets[i]=RegionRuleSet.RuleOverrideType.ALLOW;
        rent.refillRentTime(); rent.setResidentTeam(team);
        h.setBlock(origin.east(),com.ashley.ceconomy.registry.BlockRegistry.BANK.get());
        h.setBlock(origin.east(2),com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get());
        h.setBlock(origin.east(3),Blocks.GOLD_BLOCK);
        var bank=(BankBlockEntity)h.getBlockEntity(origin.east());
        var post=(TradingPostBlockEntity)h.getBlockEntity(origin.east(2));
        EconomyPlots.synchronize(bank); EconomyPlots.synchronize(post);
        h.assertTrue(SecurityHelper.canAccess(member,bank,SecurityAction.USE),"Member cannot use inherited bank");
        h.assertFalse(SecurityHelper.canAccess(member,post,SecurityAction.CONFIGURE),"Ordinary member can configure trading post");
        h.assertTrue(SecurityHelper.canAccess(owner,post,SecurityAction.CONFIGURE),"Owner cannot configure trading post");
        h.assertFalse(SecurityHelper.canAccess(ally,bank,SecurityAction.USE),"Ally inherited tenant funds");
        var creative=h.makeMockPlayer(GameType.CREATIVE);
        h.assertTrue(SecurityHelper.canAccess(creative,bank,SecurityAction.USE),"Creative tenant-security override requires OP");
        h.assertTrue(protector.savePlot(),"Initial plot snapshot failed");
        bank.getCurrencyInventory().depositCurrency(6543);
        bank.inventory.setStackInSlot(0,new ItemStack(Items.DIAMOND,3));
        post.setItem(0,new ItemStack(Items.EMERALD,17)); post.setTradeStack(new ItemStack(Items.EMERALD));
        post.setTradePrice(123); post.setTradeAmount(2); post.setBuyMode(true);
        var bankBreak=new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level,bank.getBlockPos(),bank.getBlockState(),owner);
        com.ashley.ceconomy.event.listener.BlockBreakListener.onBlockBreak(bankBreak);
        h.assertTrue(bankBreak.isCanceled(),"Nonempty bank can be broken");

        // BlockEntity.setRemoved is also invoked by actual chunk unloading; it must not delete the definition.
        var point=new Location(level,h.absolutePos(origin.east()));
        protector.setRemoved();
        h.assertTrue(RegionHelper.handleEventCancellation(null,level,ally,point,0),"Unload removed protection");
        h.assertFalse(RegionHelper.handleEventCancellation(null,level,member,point,0),"Unload lost tenant overrides");
        PersistentPlots.start(server);
        h.assertTrue(RegionHelper.handleEventCancellation(null,level,ally,point,0),"Registry restart removed protection");
        h.assertFalse(RegionHelper.handleEventCancellation(null,level,member,point,0),"Registry restart lost tenant overrides");
        protector.clearRemoved(); protector.onLoad(); rent.onLoad();
        long before=rent.rentExpirySeconds;
        h.assertValueEqual(PersistentPlots.addTime(PersistentPlots.key(level,rent.getBlockPos()),120),1,"Individual addition failed");
        RentAcceptorBlockEntity.tick(level,rent.getBlockPos(),rent.getBlockState(),rent);
        h.assertValueEqual(rent.rentExpirySeconds,before+7200,"Tick discarded over-cap addition");
        h.assertTrue(RentPayments.pay(owner,rent)!=null,"Payment shortened over-cap admin rent");
        h.assertValueEqual(rent.rentExpirySeconds,before+7200,"Payment altered over-cap rent");
        PersistentPlots.pause(true);
        long frozen=PersistentPlots.now();
        h.assertTrue(RentPayments.pay(nextOwner,rent).contains("maintenance"),"Maintenance accepted rent payment");
        PersistentPlots.start(server);
        h.assertTrue(PersistentPlots.ledger().paused,"Pause state lost on registry restart");
        h.assertValueEqual(PersistentPlots.now(),frozen,"Maintenance clock moved on registry restart");
        PersistentPlots.pause(false); protector.onLoad(); rent.onLoad();

        // Both endpoint rules apply to melee and attributed indirect damage. Mob/block impacts remain usable.
        owner.setPos(point.getX()+0.5,point.getY(),point.getZ()+0.5); member.setPos(owner.position());
        var events=new com.ashley.cplots.event.RegionProtectorEvents();
        var melee=new AttackEntityEvent(owner,member); events.checkPVP(melee);
        h.assertFalse(melee.isCanceled(),"Explicit ALLOW endpoints rejected melee");
        var arrow=new Arrow(EntityType.ARROW,level); arrow.setOwner(owner);
        var mob=new Cow(EntityType.COW,level); mob.setPos(owner.position());
        protector.profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.PREVENT; protector.markUpdated();
        var mobImpact=new ProjectileImpactEvent(arrow,new EntityHitResult(mob)); events.checkProjectileImpact(mobImpact);
        h.assertFalse(mobImpact.isCanceled(),"PvP rule canceled projectile hitting mob");
        var blockImpact=new ProjectileImpactEvent(arrow,new BlockHitResult(owner.position(),net.minecraft.core.Direction.UP,point.getBlockPos(),false)); events.checkProjectileImpact(blockImpact);
        h.assertFalse(blockImpact.isCanceled(),"PvP rule canceled projectile hitting block");
        var indirect=new LivingIncomingDamageEvent(member,new DamageContainer(level.damageSources().arrow(arrow,owner),4)); events.checkDamage(indirect);
        h.assertTrue(indirect.isCanceled(),"Indirect player damage ignored PvP prevention");
        protector.profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated();
        member.setPos(owner.getX()+50,owner.getY(),owner.getZ());
        h.assertFalse(RegionHelper.allowsPvp(owner,member),"Undefined victim endpoint permitted PvP");
        h.assertFalse(RegionHelper.allowsPvp(member,owner),"Undefined attacker endpoint permitted PvP");
        // A higher-priority rule at the victim must not mask the attacker's independent lower-priority rule.
        BlockPos boundary=origin.south(3);
        h.setBlock(boundary,BlockRegistry.REGION_PROTECTOR.get());
        var high=(RegionProtectorBlockEntity)h.getBlockEntity(boundary); high.onLoad();
        high.profile.setOffset(new Location(level,2,0,-3)); high.profile.setSize(new Location(level,1,1,1));
        high.profile.setPriority(10); high.profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.PREVENT; high.markUpdated();
        var victimPos=h.absolutePos(origin.east(2)); member.setPos(victimPos.getX()+0.5,victimPos.getY(),victimPos.getZ()+0.5);
        h.assertFalse(RegionHelper.allowsPvp(owner,member),"Higher-priority victim prevention was ignored");
        high.profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.ALLOW; high.markUpdated();
        h.assertTrue(RegionHelper.allowsPvp(owner,member),"Higher-priority victim ALLOW did not resolve independently");
        protector.profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.PREVENT; protector.markUpdated();
        h.assertFalse(RegionHelper.allowsPvp(owner,member),"Victim ALLOW incorrectly overrode attacker prevention");
        h.setBlock(boundary,Blocks.AIR);

        // Expiry is immediate, including count release and removal of duplicate CEconomy owner fields.
        rent.rentExpirySeconds=PersistentPlots.now(); rent.markUpdated(); PersistentPlots.expire();
        h.assertValueEqual(team.getRentAcceptorCountOfType(level,"Commercial"),0,"Expiry did not release limit immediately");
        h.assertTrue(bank.getSecurityProfile().getOwnerID()==null,"Expired bank remained locked to former owner");
        h.assertFalse(post.isOwner(owner),"Expired trading post retained duplicate owner UUID");
        h.assertTrue(protector.loadPlot(level),"Reset failed");
        h.assertTrue(h.getBlockEntity(origin.east())==bank,"Template replaced bank block entity");
        h.assertTrue(h.getBlockEntity(origin.east(2))==post,"Template replaced trading post block entity");
        h.assertValueEqual(bank.getCurrencyInventory().getCurrency(),6543L,"Reset lost bank balance");
        h.assertValueEqual(bank.inventory.getStackInSlot(0).getCount(),3,"Reset cleared bank inventory");
        h.assertValueEqual(post.getItem(0).getCount(),17,"Reset cleared real trading stock");
        h.assertValueEqual(post.getTradePrice(),123L,"Reset overwrote trade settings");
        rent.refillRentTime(); rent.setResidentTeam(next);
        h.assertTrue(SecurityHelper.canAccess(nextOwner,bank,SecurityAction.USE),"Repeat tenant did not inherit money");
        h.assertFalse(SecurityHelper.canAccess(owner,bank,SecurityAction.USE),"Former tenant retained bank access");
        team.removeMember(member); next.addMember(member); h.assertTrue(SecurityHelper.canAccess(member,post,SecurityAction.USE),"New membership did not grant stock access");
        next.changeOwner(member);
        h.assertTrue(SecurityHelper.canAccess(member,post,SecurityAction.CONFIGURE),"Ownership transfer did not grant configuration");
        h.assertFalse(SecurityHelper.canAccess(nextOwner,post,SecurityAction.CONFIGURE),"Former owner retained configuration after transfer");
        next.changeOwner(nextOwner);
        next.removeMember(member);
        h.assertTrue(SecurityHelper.canAccess(member,post,SecurityAction.USE),"Public customer cannot trade");
        h.assertFalse(SecurityHelper.canAccess(member,post,SecurityAction.CONFIGURE),"Removed member retained stock/settings access");
        next.changeOwner(nextOwner); rent.emptyRentTime();
        h.assertValueEqual(next.getRentAcceptorCountOfType(level,"Commercial"),0,"Cancellation did not release limit immediately");
        protector.profile.getRuleSet().ruleSets[2]=RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated();
        h.assertTrue(SecurityHelper.canAccess(ally,bank,SecurityAction.USE),"Vacant preserved bank is not unlocked under ALLOW region rule");
        h.setBlock(origin,Blocks.AIR);
        h.assertTrue(!PersistentPlots.ledger().regions.containsKey(PersistentPlots.key(level,h.absolutePos(origin))),"Confirmed removal retained protection");

        // Persist an unloaded dimension fixture for verification by a separate JVM, with maintenance active.
        var nether=server.getLevel(Level.NETHER); var remote=new BlockPos(24000,100,24000);
        var remoteChunk=nether.getChunkAt(remote);
        nether.setBlock(remote,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState(),2);
        nether.setBlock(remote.east(),BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState(),2);
        var remoteProtector=(RegionProtectorBlockEntity)nether.getBlockEntity(remote);
        var remoteRent=(RentAcceptorBlockEntity)nether.getBlockEntity(remote.east());
        remoteProtector.onLoad(); remoteRent.onLoad();
        remoteProtector.profile.setGlobal(true); remoteProtector.profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
        remoteProtector.profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.ALLOW; remoteProtector.markUpdated(); remoteProtector.checkForRentAcceptors();
        remoteRent.rentType="Commercial"; remoteRent.maxRentHours=5; remoteRent.regionRuleSetOverride.ruleSets[0]=RegionRuleSet.RuleOverrideType.ALLOW;
        remoteRent.refillRentTime(); remoteRent.setResidentTeam(next);
        server.saveEverything(true,true,true);
        nether.unload(remoteChunk);
        h.assertTrue(remoteProtector.isRemoved(),"Actual chunk unload did not remove its live block entity");
        h.assertTrue(RegionHelper.getPrioritizedRegionProfile(new Location(nether,0,100,0),0)!=null,"Actual chunk unload deleted global protection");
        // Exercise the first-upgrade read-only census from native chunk NBT, without visiting the plot.
        PersistentPlots.ledger().regions.remove(RESTART_REGION); PersistentPlots.ledger().leases.remove(RESTART_LEASE);
        PersistentPlots.ledger().indexed=false; PersistentPlots.save();
        PersistentPlots.start(server);
        h.assertTrue(RegionHelper.getPrioritizedRegionProfile(new Location(server.getLevel(Level.NETHER),0,100,0),0)!=null,"Persisted global region missing in its own dimension");
        h.assertTrue(RegionHelper.getPrioritizedRegionProfile(new Location(level,0,100,0),0)==null,"Global region leaked into Overworld");
        h.assertValueEqual(PersistentPlots.addTime(null,60),1,"All-plot addition missed unloaded dimension fixture");
        PersistentPlots.pause(true); h.succeed();
    }
}
