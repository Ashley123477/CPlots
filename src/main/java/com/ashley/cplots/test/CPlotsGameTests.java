package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.packet.PacketAccess;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.screen.menu.RentAcceptorMenu;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.ceconomy.api.currency.inventory.CurrencyInventory;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cplots")
@PrefixGameTestTemplate(false)
public final class CPlotsGameTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);
    private static MineGeneratorBlockEntity mine(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegistry.MINE_GENERATOR.get());
        return (MineGeneratorBlockEntity) helper.getBlockEntity(POS);
    }
    private static RentAcceptorBlockEntity rent(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegistry.RENT_ACCEPTOR.get());
        return (RentAcceptorBlockEntity) helper.getBlockEntity(POS);
    }
    private static RegionProtectorBlockEntity protector(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegistry.REGION_PROTECTOR.get());
        return (RegionProtectorBlockEntity) helper.getBlockEntity(POS);
    }
    private static void smallMine(MineGeneratorBlockEntity mine, GameTestHelper helper) {
        mine.setRegionOffset(new Location(helper.getLevel(), 1, 0, 0));
        mine.setRegionSize(new Location(helper.getLevel(), 3, 3, 3));
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void mineInventoryAndOuterLayerSurviveReload(GameTestHelper helper) {
        var mine = mine(helper); smallMine(mine, helper);
        mine.setHasOuterLayer(true); mine.setItem(0, new ItemStack(Items.STONE)); mine.setItem(1, new ItemStack(Items.DIAMOND_ORE, 17));
        CompoundTag tag = mine.saveWithoutMetadata(helper.getLevel().registryAccess());
        var loaded = new MineGeneratorBlockEntity(mine.getBlockPos(), mine.getBlockState());
        loaded.loadWithComponents(tag, helper.getLevel().registryAccess()); loaded.setLevel(helper.getLevel());
        helper.assertTrue(loaded.hasOuterLayer(), "Outer layer was lost on reload");
        helper.assertValueEqual(loaded.getRegionSize(), new BlockPos(3,3,3), "Mine size changed");
        helper.assertValueEqual(loaded.getItem(1).getCount(), 17, "Mine inventory was lost"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void mineFillsInteriorAndShellWithoutConsumingPalette(GameTestHelper helper) {
        var mine = mine(helper); smallMine(mine, helper); mine.setHasOuterLayer(true);
        mine.setItem(0, new ItemStack(Items.STONE, 3)); mine.setItem(1, new ItemStack(Items.DIAMOND_ORE, 5));
        helper.assertTrue(mine.resetMine(), "Mine did not reset");
        helper.assertBlockPresent(Blocks.DIAMOND_ORE, POS.offset(2,1,1));
        helper.assertBlockPresent(Blocks.STONE, POS.offset(1,0,0));
        helper.assertBlockPresent(BlockRegistry.MINE_GENERATOR.get(), POS);
        helper.assertValueEqual(mine.getItem(1).getCount(), 5, "Palette was consumed");
        helper.assertValueEqual(mine.getFillPercentage(), 100.0, "Fill denominator includes wrong blocks"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void invalidPaletteDoesNotEraseMine(GameTestHelper helper) {
        var mine = mine(helper); smallMine(mine, helper); mine.setItem(0, new ItemStack(Items.STICK));
        helper.setBlock(POS.east(), Blocks.GOLD_BLOCK);
        helper.assertFalse(mine.resetMine(), "Non-block palette reset the mine");
        helper.assertBlockPresent(Blocks.GOLD_BLOCK, POS.east()); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void loadedMineRegionsCoverOffsetsBeyondSixteenBlocks(GameTestHelper helper) {
        var mine = mine(helper); mine.setRegionOffset(new Location(helper.getLevel(), 40,0,0));
        mine.setRegionSize(new Location(helper.getLevel(), 2,2,2)); MineRegions.add(mine);
        helper.assertTrue(MineRegions.contains(helper.getLevel(), net.minecraft.world.phys.Vec3.atCenterOf(mine.getBlockPos().offset(40,0,0))), "Large mine offset was not recognized");
        MineRegions.remove(mine); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void globalProtectionIsScopedToItsDimension(GameTestHelper helper) {
        var block = protector(helper); block.profile.setGlobal(true);
        block.profile.getRuleSet().ruleSets[0] = RegionRuleSet.RuleOverrideType.PREVENT;
        block.profile.setPriority(1_000_000); block.markUpdated();
        block.onLoad();
        helper.assertValueEqual(RegionHelper.getPrioritizedRegionProfile(new Location(helper.getLevel(), block.getBlockPos()),0), block.profile, "Profile was not registered");
        var other = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(RegionHelper.getPrioritizedRegionProfile(new Location(other, block.getBlockPos()),0) == null, "Protection leaked into another dimension");
        block.setRemoved(); helper.setBlock(POS,Blocks.AIR); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void regionRulesAndOffsetsSurviveReload(GameTestHelper helper) {
        var block = protector(helper); block.profile.setOffset(new Location(helper.getLevel(),-3,2,7));
        block.profile.setSize(new Location(helper.getLevel(),4,5,6)); block.profile.setPriority(8);
        block.profile.getRuleSet().ruleSets[2] = RegionRuleSet.RuleOverrideType.PREVENT;
        var loaded = new RegionProtectorBlockEntity(block.getBlockPos(),block.getBlockState());
        loaded.loadWithComponents(block.saveWithoutMetadata(helper.getLevel().registryAccess()),helper.getLevel().registryAccess()); loaded.setLevel(helper.getLevel());
        helper.assertValueEqual(loaded.profile.getOffset().getBlockPos(),new BlockPos(-3,2,7),"Region offset lost");
        helper.assertValueEqual(loaded.profile.getLevel(),helper.getLevel(),"Profile level was not bound after load");
        helper.assertValueEqual(loaded.profile.getRuleSet().ruleSets[2],RegionRuleSet.RuleOverrideType.PREVENT,"Protection rule lost"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void epochRentClockSurvivesReloadWithoutNanoTimeRecovery(GameTestHelper helper) {
        var rent = rent(helper); rent.maxRentHours = 1; rent.refillRentTime(); rent.rentExpirySeconds -= 60;
        var tag = rent.saveWithoutMetadata(helper.getLevel().registryAccess());
        var loaded = new RentAcceptorBlockEntity(rent.getBlockPos(), rent.getBlockState());
        loaded.loadWithComponents(tag,helper.getLevel().registryAccess());
        helper.assertTrue(Math.abs(loaded.getRemainingRentSeconds()-3540) <= 2,"Epoch rent timer lost remaining time");
        tag.remove("RentExpirySeconds"); tag.putInt("ClockVersion",1); tag.putLong("LastRentRefreshTime",System.currentTimeMillis()/1000-60);
        loaded.loadWithComponents(tag,helper.getLevel().registryAccess());
        helper.assertTrue(Math.abs(loaded.getRemainingRentSeconds()-3540) <= 2,"Previous epoch save was not retained");
        tag.remove("ClockVersion"); tag.putLong("SystemTime",10000); tag.putLong("LastRentRefreshTime",9940);
        loaded.loadWithComponents(tag,helper.getLevel().registryAccess());
        helper.assertValueEqual(loaded.getRemainingRentSeconds(),0,"Obsolete nanoTime clock granted recovery rent"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void stoppingRentReleasesOwnershipAndLimitImmediately(GameTestHelper helper) {
        var rent = rent(helper); var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var team = RegionTeam.create("test_" + java.util.UUID.randomUUID(),player,null);
        rent.rentType = "Residential"; rent.refillRentTime(); rent.setResidentTeam(team);
        helper.assertValueEqual(team.getRentAcceptorCountOfType(helper.getLevel(),"Residential"),1,"Ownership not indexed immediately");
        rent.emptyRentTime();
        helper.assertTrue(rent.residentTeamID == null,"Resident still owns stopped rent");
        helper.assertValueEqual(team.getRentAcceptorCountOfType(helper.getLevel(),"Residential"),0,"Stopped rent still consumes limit");
        team.delete(); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void walletAndBankPaymentIsAtomicAndUsesComponents(GameTestHelper helper) {
        var wallet = new ItemStack(com.ashley.ceconomy.registry.ItemRegistry.WALLET.get());
        wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(),40L);
        CurrencyInventory bank = new CurrencyInventory(1000) {
            private long amount = 80;
            public long getCurrency() { return amount; }
            public void setCurrency(long amount) { this.amount = amount; }
        };
        helper.assertFalse(RentPayments.withdraw(wallet,bank,130),"Insufficient payment succeeded");
        helper.assertValueEqual(wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(),0L),40L,"Failed payment changed wallet");
        helper.assertValueEqual(bank.getCurrency(),80L,"Failed payment changed bank");
        helper.assertTrue(RentPayments.withdraw(wallet,bank,100),"Combined payment failed");
        helper.assertValueEqual(wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(),0L),0L,"Wallet component not updated");
        helper.assertValueEqual(bank.getCurrency(),20L,"Bank remainder incorrect"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void menuValidityUsesRealRentAcceptor(GameTestHelper helper) {
        var rent = rent(helper); var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(rent.getBlockPos().getX()+0.5,rent.getBlockPos().getY(),rent.getBlockPos().getZ()+0.5);
        var menu = new RentAcceptorMenu(1,player.getInventory(),rent);
        helper.assertTrue(menu.stillValid(player),"Nearby rent menu was immediately invalid");
        player.setPos(rent.getBlockPos().getX()+100,rent.getBlockPos().getY(),rent.getBlockPos().getZ());
        helper.assertFalse(menu.stillValid(player),"Distant player retained rent menu"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void plotRestorePreservesBoundaryInventory(GameTestHelper helper) {
        var protector = protector(helper); protector.profile.setType(RegionProfile.Type.RESIDENTIAL);
        protector.profile.setOffset(new Location(helper.getLevel(),1,0,0)); protector.profile.setSize(new Location(helper.getLevel(),1,1,1));
        helper.setBlock(POS.east(),Blocks.GOLD_BLOCK); helper.setBlock(POS.east(2),Blocks.CHEST);
        var chest = (ChestBlockEntity) helper.getBlockEntity(POS.east(2)); chest.setItem(0,new ItemStack(Items.DIAMOND,7));
        helper.assertTrue(protector.savePlot(),"Plot snapshot failed"); helper.setBlock(POS.east(),Blocks.DIRT);
        helper.assertTrue(protector.loadPlot(helper.getLevel()),"Plot restore failed");
        helper.assertBlockPresent(Blocks.GOLD_BLOCK,POS.east());
        helper.assertValueEqual(chest.getItem(0).getCount(),7,"Restore cleared inventory outside the saved region"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void packetValidationRejectsUnsafeRegionAndRuleValues(GameTestHelper helper) {
        helper.assertFalse(PacketAccess.validRegion(new BlockPos(-1,16,16)),"Negative size accepted");
        helper.assertFalse(PacketAccess.validOperationRegion(new BlockPos(256,256,256)),"Oversized region accepted");
        helper.assertFalse(PacketAccess.validRule(6,(byte)1),"Out of range rule accepted");
        helper.assertFalse(PacketAccess.validRule(0,(byte)9),"Unknown rule override accepted");
        helper.assertTrue(PacketAccess.validRegion(new BlockPos(16,16,16)),"Ordinary region rejected"); helper.succeed();
    }

    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void offlinePartyChangesPreservePlotsAndRevokeDepartedMembers(GameTestHelper helper) {
        var oldOwner = java.util.UUID.randomUUID(); var newOwner = java.util.UUID.randomUUID();
        var ally = java.util.UUID.randomUUID();
        var team = com.ashley.cplots.team.RegionTeam.create("offline_sync_" + oldOwner, null, java.util.UUID.randomUUID());
        team.syncPartyMembers(java.util.Map.of(oldOwner,"OldOwner",newOwner,"NewOwner"),oldOwner);
        team.addRentAcceptorPosition(rent(helper));
        team.changeOwner(newOwner);
        helper.assertValueEqual(team.getOwnerUUID(),newOwner,"Offline ownership transfer failed");
        helper.assertValueEqual(team.getMembers().stream().filter(com.ashley.cplots.team.RegionTeamMember::isOwner).count(),1L,"Multiple owners retained");
        team.syncPartyMembers(java.util.Map.of(newOwner,"RenamedOwner"),newOwner);
        helper.assertValueEqual(team.getMembers().size(),1,"Departed member retained plot permission");
        helper.assertValueEqual(team.getMembers().getFirst().getName(),"RenamedOwner","Member name did not refresh");
        helper.assertValueEqual(team.getOwnedRentAcceptorPositions().size(),1,"Party sync lost plot ownership");
        team.setAlly(ally,"OfflineAlly",true); team.setAlly(ally,"RenamedAlly",true);
        helper.assertValueEqual(team.getAllies().size(),1,"Repeated ally event duplicated permission");
        team.setAlly(ally,"RenamedAlly",false);
        helper.assertTrue(team.getAllies().isEmpty(),"Offline ally retained permission after removal");
        team.delete(); helper.succeed();
    }
}

