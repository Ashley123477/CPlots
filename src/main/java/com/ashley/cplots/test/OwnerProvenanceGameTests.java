package com.ashley.cplots.test;

import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.block.entity.*;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.compat.EconomyPlots;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

/** Only synthetic native fixtures in the dedicated run-owner-tests world. */
@GameTestHolder("cplots_owners") @PrefixGameTestTemplate(false)
public final class OwnerProvenanceGameTests {
    public static final UUID VERIFIED=UUID.fromString("fda8c92e-5d21-4282-95e3-ff5c948c59bf");
    public static BlockPos origin(int state) { return new BlockPos(30008+state*32,110,30008); }
    private static Block[] blocks() {
        return new Block[]{com.ashley.ceconomy.registry.BlockRegistry.BANK.get(),
                com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get(),
                com.ashley.ceconomy.registry.BlockRegistry.CURRENCY_NETWORK_CABLE.get(),
                com.ashley.ceconomy.registry.BlockRegistry.CURRENCY_NETWORK_CABLE_BLOCK.get(),
                com.ashley.ceconomy.registry.BlockRegistry.CURRENCY_NETWORK_GATE.get()};
    }
    public static void check(GameTestHelper h,ServerLevel level,int state) {
        var lease=PersistentPlots.ledger().leases.get(PersistentPlots.key(level,origin(state).north()));
        h.assertTrue(lease!=null,"Missing fixture lease "+state);
        for(int i=1;i<=5;i++) {
            var block=level.getBlockEntity(origin(state).east(i));
            h.assertTrue(EconomyPlots.managed(block),"Untracked secured economy block "+state+"/"+i);
            var secured=(ISecuredBlock)block;
            EconomyPlots.synchronize(block);
            UUID expected=state==1 ? VERIFIED : state==2 ? RegionTeamHelper.getTeam(lease.tenant).getOwnerUUID() : null;
            String name=state==0 ? (i==2 ? "Astan92" : "adamsong") : state==1 ? "verified_original" : state==2 ? RegionTeamHelper.getTeam(lease.tenant).getName() : "";
            h.assertTrue(Objects.equals(secured.getSecurityProfile().getOwnerID(),expected),"Owner UUID changed "+state+"/"+i);
            h.assertValueEqual(secured.getSecurityProfile().getOwnerName(),name,"Owner name changed "+state+"/"+i);
            h.assertValueEqual(block.getPersistentData().getString("CEconomyConversion"),"unresolved-fixture-"+i,"Migration metadata changed");
            var tag=block.getPersistentData().getCompound(EconomyPlots.PROVENANCE);
            if(state<2) {
                h.assertTrue(lease.tenancyId==null && !lease.securityReleased,"Initial vacancy invented release history");
                h.assertTrue(tag.isEmpty(),"Initial vacancy invented block assignment");
            } else {
                h.assertValueEqual(tag.getString(state==2 ? "assigned" : "released"),lease.tenancyId.toString(),"Missing tenancy provenance");
            }
        }
        var bank=(BankBlockEntity)level.getBlockEntity(origin(state).east());
        var post=(TradingPostBlockEntity)level.getBlockEntity(origin(state).east(2));
        h.assertValueEqual(bank.getCurrencyInventory().getCurrency(),9876L,"Bank balance lost");
        h.assertValueEqual(bank.inventory.getStackInSlot(0).getCount(),3,"Bank inventory lost");
        h.assertValueEqual(post.getItem(0).getCount(),19,"Trading stock lost");
        h.assertValueEqual(post.getTradePrice(),321L,"Trading settings lost");
    }
    public static void unloadReload(GameTestHelper h,ServerLevel level,int state) {
        unloadRestore(h,level,state);
        check(h,level,state);
    }
    public static void unloadRestore(GameTestHelper h,ServerLevel level,int state) {
        var chunk=level.getChunkAt(origin(state));
        var old=level.getBlockEntity(origin(state).east());
        var lifecycleBlock=level.getBlockEntity(origin(state));
        var saved=chunk.getBlockEntities().values().stream().map(b -> b.saveWithFullMetadata(level.registryAccess())).toList();
        level.getServer().saveEverything(true,true,true);
        h.assertTrue(chunk.getBlockEntities().get(old.getBlockPos())==old,"Fixture bank not in unload chunk: "+state);
        level.unload(chunk);
        h.assertTrue(lifecycleBlock.isRemoved() && chunk.getBlockEntities().isEmpty(),"Fixture chunk was not actually unloaded: "+state);
        PersistentPlots.start(level.getServer());
        // Level.unload clears live entities; the holder remains cached. Restore via the native NBT loader.
        // A second JVM separately verifies the real on-disk chunk-save/load path for every state.
        for(var tag:saved) {
            var pos=new BlockPos(tag.getInt("x"),tag.getInt("y"),tag.getInt("z"));
            var block=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos,level.getBlockState(pos),tag,level.registryAccess());
            h.assertTrue(block!=null,"Native NBT loader rejected fixture");
            level.setBlockEntity(block); block.onLoad();
        }
        h.assertTrue(level.getBlockEntity(origin(state).east())!=old,"Fixture did not reload through native NBT");
    }
    @GameTest(templateNamespace="cplots_owners",template="test_empty",timeoutTicks=400)
    public static void initialOwnersAndTenancyProvenance(GameTestHelper h) {
        PersistentPlots.pause(false);
        var level=h.getLevel().getServer().getLevel(Level.NETHER);
        SnapshotTestChunks.prepare(h,level,origin(0),new BlockPos(166,1,1),()->initialOwnersAndTenancyProvenance(h,level));
    }
    private static void initialOwnersAndTenancyProvenance(GameTestHelper h,ServerLevel level) {
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var team=RegionTeam.create("owner_provenance_"+UUID.randomUUID(),player,null);
        for(int state=0;state<6;state++) {
            var pos=origin(state); level.getChunkAt(pos);
            // Idempotent reconstruction of our labelled synthetic fixtures only.
            level.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            level.setBlock(pos.north(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            for(int i=1;i<=5;i++) level.setBlock(pos.east(i),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            PersistentPlots.ledger().regions.remove(PersistentPlots.key(level,pos));
            PersistentPlots.ledger().leases.remove(PersistentPlots.key(level,pos.north())); PersistentPlots.save();
            level.setBlock(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState(),3);
            level.setBlock(pos.north(),BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState(),3);
            var protector=(RegionProtectorBlockEntity)level.getBlockEntity(pos);
            var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos.north());
            rent.onLoad(); protector.onLoad();
            protector.profile.setType(RegionProfile.Type.COMMERCIAL);
            protector.profile.setOffset(new Location(level,1,0,0)); protector.profile.setSize(new Location(level,5,1,1));
            for(int rule=0;rule<3;rule++) protector.profile.getRuleSet().ruleSets[rule]=RegionRuleSet.RuleOverrideType.ALLOW;
            protector.markUpdated(); protector.checkForRentAcceptors();
            rent.rentType="Commercial"; rent.maxRentHours=24; rent.lastRentDepleteTimeSeconds=12; rent.markUpdated();
            var palette=blocks();
            for(int i=1;i<=5;i++) {
                level.setBlock(pos.east(i),palette[i-1].defaultBlockState(),3);
                var block=level.getBlockEntity(pos.east(i));
                ((ISecuredBlock)block).setSecurityOwner(state==1 ? VERIFIED : null,state==1 ? "verified_original" : i==2 ? "Astan92" : "adamsong");
                block.getPersistentData().putString("CEconomyConversion","unresolved-fixture-"+i);
                block.setChanged(); EconomyPlots.synchronize(block);
            }
            var bank=(BankBlockEntity)level.getBlockEntity(pos.east());
            bank.getCurrencyInventory().depositCurrency(9876); bank.inventory.setStackInSlot(0,new ItemStack(Items.DIAMOND,3));
            var post=(TradingPostBlockEntity)level.getBlockEntity(pos.east(2));
            post.setItem(0,new ItemStack(Items.EMERALD,19)); post.setTradeStack(new ItemStack(Items.EMERALD)); post.setTradePrice(321);
            if(state<2) {
                check(h,level,state);
                var outsider=h.makeMockPlayer(GameType.SURVIVAL);
                h.assertTrue(new EconomyPlots().checkAccess(outsider,level,pos.east(),bank,SecurityAction.USE)==SecurityDecision.PASS,"Vacancy overrides existing local owner");
                h.assertTrue(new EconomyPlots().getSecurityDomain(level,pos.east(),bank).isEmpty(),"Initial vacancy overrides existing network domain");
            } else {
                h.assertTrue(protector.savePlot(),"Could not save isolated fixture template");
                rent.refillRentTime(); rent.setResidentTeam(team);
                for(int i=1;i<=5;i++) {
                    var block=level.getBlockEntity(pos.east(i)); EconomyPlots.synchronize(block);
                    h.assertTrue(SecurityHelper.canAccess(player,(ISecuredBlock)block,SecurityAction.CONFIGURE),"Tenant cannot configure secured block");
                    h.assertTrue(Objects.equals(((ISecuredBlock)block).getSecurityProfile().getOwnerID(),team.getOwnerUUID()),"Rental did not transfer ownership");
                }
                // Save and unload while occupied before each termination path.
                unloadRestore(h,level,state);
                rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos.north()); rent.onLoad();
                protector=(RegionProtectorBlockEntity)level.getBlockEntity(pos); protector.onLoad(); protector.checkForRentAcceptors();
                if(state==3) { rent.rentExpirySeconds=PersistentPlots.now(); rent.markUpdated(); PersistentPlots.expire(); }
                if(state==4) rent.emptyRentTime();
                if(state==5) h.assertTrue(protector.loadPlot(level),"Explicit isolated reset failed");
                check(h,level,state);
            }
            unloadReload(h,level,state);
        }
        // Leave all six states saved/unloaded for a genuinely separate-JVM verification.
        level.getServer().saveEverything(true,true,true);
        for(int state=0;state<6;state++) level.unload(level.getChunkAt(origin(state)));
        h.succeed();
    }
}
