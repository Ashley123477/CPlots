package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.compat.EconomyPlots;
import com.ashley.cplots.event.RegionProtectorEvents;
import com.ashley.cplots.file.PlotBlockPlaceLimitFile;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.Files;
import java.util.*;

@GameTestHolder("cplots_fourth_review") @PrefixGameTestTemplate(false)
public final class FourthReviewGameTests {
    private static RegionProtectorBlockEntity protector(ServerLevel level,BlockPos pos) {
        level.getChunkAt(pos);
        level.setBlockAndUpdate(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.north(),BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var block=(RegionProtectorBlockEntity)level.getBlockEntity(pos);
        ((RentAcceptorBlockEntity)level.getBlockEntity(pos.north())).onLoad(); block.onLoad();
        return block;
    }
    private static ResourceLocation id(RegionProtectorBlockEntity block) {
        var dimension=block.getLevel().dimension().location(); var pos=block.getBlockPos();
        return ResourceLocation.fromNamespaceAndPath("cplots","plots/"+dimension.getNamespace()+"/"+dimension.getPath()
                +"/x"+pos.getX()+"y"+pos.getY()+"z"+pos.getZ());
    }
    private static void write(RegionProtectorBlockEntity block,CompoundTag tag) throws Exception {
        var file=PlotTemplateSafety.file((ServerLevel)block.getLevel(),id(block));
        Files.createDirectories(file.getParent()); NbtIo.writeCompressed(tag,file);
    }
    private static void intact(GameTestHelper h,RegionProtectorBlockEntity block,BlockPos chest,ArmorStand entity,UUID tenancy) {
        h.assertValueEqual(((ChestBlockEntity)h.getLevel().getBlockEntity(chest)).getItem(0).getCount(),7,"Invalid entity cleared inventory");
        h.assertTrue(entity.isAlive(),"Invalid entity caused existing entity removal");
        var rent=block.profile.getRentAcceptor();
        h.assertTrue(rent.getResidentTeam()!=null && !rent.isPlotReset,"Invalid entity completed the reset");
        h.assertTrue(tenancy.equals(PersistentPlots.tenant(block.profile).tenancyId),"Invalid entity changed the tenancy");
    }
    @GameTest(templateNamespace="cplots_fourth_review",template="test_empty")
    public static void unavailableEntitiesAndPassengersRefuseResetBeforeCleanup(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var block=protector(level,h.absolutePos(new BlockPos(1,2,1)));
        block.profile.setType(RegionProfile.Type.RESIDENTIAL); block.profile.setOffset(new Location(level,2,0,0));
        block.profile.setSize(new Location(level,3,2,2)); block.markUpdated();
        var rent=block.profile.getRentAcceptor(); rent.rentType="Residential";
        var team=RegionTeam.create("entity_"+UUID.randomUUID(),h.makeMockPlayer(GameType.SURVIVAL),null);
        rent.refillRentTime(); rent.setResidentTeam(team); var tenancy=PersistentPlots.tenant(block.profile).tenancyId;
        var chest=block.getBlockPos().east(2); level.setBlockAndUpdate(chest,Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity)level.getBlockEntity(chest)).setItem(0,new ItemStack(Items.DIAMOND,7));
        var entity=new ArmorStand(level,chest.getX()+.5,chest.getY(),chest.getZ()+1.5);
        entity.setNoGravity(true); level.addFreshEntity(entity);
        h.assertTrue(block.savePlot(),"Could not save entity fixture");
        var valid=NbtIo.readCompressed(PlotTemplateSafety.file(level,id(block)),NbtAccounter.unlimitedHeap());
        h.assertValueEqual(valid.getList("entities",Tag.TAG_COMPOUND).size(),1,"Fixture lacks a saved entity");
        for(String name:new String[]{"missing_mod:pet","bad entity id","","minecraft:player"}) {
            var invalid=valid.copy(); invalid.getList("entities",Tag.TAG_COMPOUND).getCompound(0).getCompound("nbt").putString("id",name);
            write(block,invalid); h.assertFalse(block.loadPlot(level),"Invalid saved entity accepted: "+name);
            intact(h,block,chest,entity,tenancy);
        }
        var passenger=valid.copy(); var nested=new CompoundTag(); nested.putString("id","minecraft:pig");
        var missing=new CompoundTag(); missing.putString("id","missing_mod:passenger");
        var children=new ListTag(); children.add(missing); nested.put("Passengers",children);
        var passengers=new ListTag(); passengers.add(nested);
        passenger.getList("entities",Tag.TAG_COMPOUND).getCompound(0).getCompound("nbt").put("Passengers",passengers);
        write(block,passenger); h.assertFalse(block.loadPlot(level),"Unknown nested passenger was accepted");
        intact(h,block,chest,entity,tenancy);
        Files.delete(PlotTemplateSafety.file(level,id(block)));
        level.getStructureManager().getOrCreate(id(block)).load(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),passenger);
        h.assertFalse(block.loadPlot(level),"Cached template bypassed entity validation"); intact(h,block,chest,entity,tenancy);
        write(block,valid); h.assertTrue(block.loadPlot(level),"Valid repaired entity snapshot failed");
        h.assertFalse(entity.isAlive(),"Successful reset kept the old entity");
        h.assertValueEqual(level.getEntitiesOfClass(ArmorStand.class,block.profile.getRegion()).size(),1,"Valid entity was lost or duplicated");
        team.delete(); h.succeed();
    }
    private static void selected(GameTestHelper h,RegionProtectorBlockEntity expected,BlockPos target) {
        var level=h.getLevel(); var location=new Location(level,target);
        h.assertTrue(RegionHelper.getPrioritizedRegionProfile(location,1)==expected.profile,"Placement chose a different equal-priority plot");
        h.assertTrue(RegionHelper.getPrioritizedRegionProfile(location,2)==expected.profile,"Type/spawn selection used a different plot");
        h.assertTrue(EconomyPlots.plot(level,target)==expected.profile,"Economy ownership chose a different plot");
    }
    @GameTest(templateNamespace="cplots_fourth_review",template="test_empty")
    public static void overlapsShareStableSelectionAndPreservePreventConflicts(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(1,2,1)); var target=pos.east(3);
        var first=protector(level,pos); var second=protector(level,pos.east(8));
        var expected=PersistentPlots.key(level,first.getBlockPos()).compareTo(PersistentPlots.key(level,second.getBlockPos()))<0 ? first : second;
        var other=expected==first ? second : first;
        for(var block:List.of(first,second)) {
            block.profile.setOffset(new Location(level,target.subtract(block.getBlockPos())));
            block.profile.setSize(new Location(level,block==expected ? 4 : 8,2,2));
            block.profile.setPriority(100); block.profile.setType(block==expected ? RegionProfile.Type.RESIDENTIAL : RegionProfile.Type.COMMERCIAL);
            for(int i=0;i<6;i++) block.profile.getRuleSet().ruleSets[i]=RuleOverrideType.ALLOW;
            block.markUpdated(); block.checkForRentAcceptors();
        }
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        try {
            for(var order:List.of(List.of(first,second),List.of(second,first))) {
                for(var block:order) RegionHelper.allProfiles.remove(new RegionHelper.RegionKey(level.dimension(),block.getBlockPos()));
                for(var block:order) RegionHelper.allProfiles.put(new RegionHelper.RegionKey(level.dimension(),block.getBlockPos()),block.profile);
                selected(h,expected,target);
            }
            // Reinstall native ledger-backed profiles in the opposite order as on chunk reload.
            other.onLoad(); expected.onLoad(); selected(h,expected,target);
            other.profile.setPriority(101); other.markUpdated(); selected(h,other,target);
            other.profile.setPriority(100); other.markUpdated(); selected(h,expected,target);
            other.profile.getRuleSet().ruleSets[1]=RuleOverrideType.PREVENT; other.markUpdated();
            h.assertTrue(RegionHelper.resolveRule(new Location(level,target),player,1)==RuleOverrideType.PREVENT,
                    "Stable selection weakened equal-priority PREVENT");
            other.profile.getRuleSet().ruleSets[1]=RuleOverrideType.ALLOW; other.markUpdated();
            var originalLimits=PlotBlockPlaceLimitFile.list;
            try {
                PlotBlockPlaceLimitFile.list=new ArrayList<>(List.of(new PlotBlockPlaceLimitFile.BlockPlaceLimitEntry("minecraft:stone",0,16)));
                level.setBlockAndUpdate(target.east(),Blocks.STONE.defaultBlockState());
                var snapshot=BlockSnapshot.create(level.dimension(),level,target);
                level.setBlockAndUpdate(target,Blocks.STONE.defaultBlockState());
                var event=new BlockEvent.EntityPlaceEvent(snapshot,Blocks.AIR.defaultBlockState(),player);
                new RegionProtectorEvents().checkBlockPlace(event);
                h.assertTrue(event.isCanceled(),"Placement used the larger losing plot's block limit");
                level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
                snapshot=BlockSnapshot.create(level.dimension(),level,target);
                level.setBlockAndUpdate(target,com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get().defaultBlockState());
                event=new BlockEvent.EntityPlaceEvent(snapshot,Blocks.AIR.defaultBlockState(),player);
                new RegionProtectorEvents().checkBlockPlace(event);
                h.assertTrue(event.isCanceled(),"Residential trading-post restriction used losing plot type");
            } finally { PlotBlockPlaceLimitFile.list=originalLimits; }
            h.succeed();
        } finally {
            for(var block:List.of(first,second)) {
                level.setBlockAndUpdate(block.getBlockPos(),Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(block.getBlockPos().north(),Blocks.AIR.defaultBlockState());
            }
        }
    }
    @GameTest(templateNamespace="cplots_fourth_review",template="test_empty")
    public static void exactQuoteControlsActualWalletPayment(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(1,2,1));
        level.setBlockAndUpdate(pos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos); rent.onLoad(); rent.rentType="Residential";
        rent.maxRentHours=1; rent.costToFillRentTime=9_007_199_254_740_993L; rent.markUpdated();
        var player=h.makeMockPlayer(GameType.SURVIVAL); var team=RegionTeam.create("quote_"+UUID.randomUUID(),player,null);
        var wallet=new ItemStack(com.ashley.ceconomy.registry.ItemRegistry.WALLET.get());
        var currency=com.ashley.ceconomy.registry.DataComponentRegistry.WALLET_CURRENCY.get();
        player.getInventory().setItem(0,wallet); wallet.set(currency,rent.costToFillRentTime-1);
        h.assertValueEqual(rent.getCostToRefillRentTime(),rent.costToFillRentTime,"Native quote lost a currency unit");
        h.assertTrue(RentPayments.pay(player,rent)!=null,"Payment accepted an underfunded wallet");
        h.assertTrue(rent.residentTeamID==null,"Insufficient payment started a tenancy");
        h.assertValueEqual(wallet.getOrDefault(currency,0L),rent.costToFillRentTime-1,"Failed payment debited the wallet");
        wallet.set(currency,rent.costToFillRentTime);
        h.assertTrue(RentPayments.pay(player,rent)==null,"Exact full-price wallet payment failed");
        h.assertValueEqual(wallet.getOrDefault(currency,-1L),0L,"Payment did not debit the exact full price");
        rent.maxRentHours=500000; rent.costToFillRentTime=1_799_999_999L;
        rent.rentExpirySeconds=rent.systemTimeSeconds+1;
        h.assertValueEqual(rent.getCostToRefillRentTime(),1_799_999_999L,"Native near-integer quote rounded down");
        rent.emptyRentTime(); team.delete(); h.succeed();
    }
}
