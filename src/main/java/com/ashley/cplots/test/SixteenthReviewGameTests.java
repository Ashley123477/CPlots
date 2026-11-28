package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.command.TeamCommands;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@GameTestHolder("cplots_sixteenth_review") @PrefixGameTestTemplate(false)
public final class SixteenthReviewGameTests {
    private static final String TEMPLATE="cplots_sixteenth_review";
    static final BlockPos CHECKPOINT=new BlockPos(31000,110,31000);
    static final UUID TEAM=UUID.fromString("04162026-0000-4000-8000-000000000028");
    static final String RENAMED="checkpoint_new";
    static Path marker(ServerLevel level) { return level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cplots/sixteenth-checkpoint.nbt"); }
    private static RentAcceptorBlockEntity rent(GameTestHelper h,BlockPos relative) {
        var level=h.getLevel(); var pos=h.absolutePos(relative);
        level.setBlockAndUpdate(pos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos); rent.onLoad();
        rent.rentType="Residential"; rent.maxRentHours=1; rent.costToFillRentTime=100; rent.fileKey=""; rent.markUpdated(); return rent;
    }
    private static ItemStack wallet(ServerPlayer player,long amount) {
        var wallet=new ItemStack(com.ashley.ceconomy.registry.ItemRegistry.WALLET.get());
        wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(),amount); player.getInventory().setItem(9,wallet); return wallet;
    }
    private static long balance(ItemStack wallet) { return wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(),0L); }
    private static PlotLedger disk(ServerLevel level) throws Exception {
        return new com.google.gson.Gson().fromJson(Files.readString(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cplots/PlotLedger.json")),PlotLedger.class);
    }
    private static PlotLedger.Lease lease(RentAcceptorBlockEntity rent) { return PersistentPlots.ledger().leases.get(PersistentPlots.key(rent.getLevel(),rent.getBlockPos())); }
    private interface Scenario { void run() throws Exception; }
    /** The non-empty directory forces a real atomic-replace failure; the original file is always restored. */
    private static void blockWrite(ServerLevel level,String file,Scenario scenario) throws Exception {
        Path target=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cplots/"+file+".json");
        Path saved=Files.createTempFile(target.getParent(),"sixteenth-original-", ".json");
        Files.move(target,saved,StandardCopyOption.REPLACE_EXISTING); boolean blocked=false;
        try {
            Files.createDirectory(target); blocked=true; Files.writeString(target.resolve("write-blocker"),"isolated GameTest failure");
            scenario.run();
        } finally {
            if(blocked) { Files.deleteIfExists(target.resolve("write-blocker")); Files.delete(target); }
            Files.move(saved,target,StandardCopyOption.REPLACE_EXISTING);
        }
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void failedInitialPaymentRestoresWalletLeaseCountsAndDisk(GameTestHelper h) throws Exception {
        var rent=rent(h,new BlockPos(2,2,2)); var level=h.getLevel();
        var actor=PublicInteractionGameTests.actor(h,rent.getBlockPos().north());
        var team=RegionTeam.create("initial_"+UUID.randomUUID(),actor,null); var wallet=wallet(actor,500);
        var old=lease(rent); String key=old.key(); var originalTag=rent.saveWithoutMetadata(level.registryAccess()); originalTag.remove("SystemTime");
        String oldDisk=new com.google.gson.Gson().toJson(disk(level).leases.get(key));
        try {
            blockWrite(level,"PlotLedger",()-> {
                h.assertTrue(RentPayments.pay(actor,rent)!=null,"Blocked ledger reported a successful payment");
                packet(actor,new RentAcceptorPacket("payrent",rent.getBlockPos()));
                h.assertValueEqual(balance(wallet),500L,"Failed initial payment consumed wallet currency");
                h.assertTrue(lease(rent)==old && rent.residentTeamID==null,"Failed initial payment published a lease");
                var after=rent.saveWithoutMetadata(level.registryAccess()); after.remove("SystemTime");
                h.assertValueEqual(after,originalTag,"Failed payment changed rent NBT/security");
                h.assertValueEqual(PersistentPlots.ledger().count(team.getId(),"Residential"),0,"Failure consumed a rental slot");
                h.assertTrue(team.getOwnedRentAcceptorPositions().isEmpty(),"Failure changed derived team positions");
            });
            h.assertValueEqual(new com.google.gson.Gson().toJson(disk(level).leases.get(key)),oldDisk,"Failed payment changed the durable lease");
            h.assertTrue(RentPayments.pay(actor,rent)==null,"Payment did not recover after storage was repaired");
            h.assertValueEqual(balance(wallet),400L,"Successful retry charged incorrectly");
            h.assertTrue(team.getId().equals(rent.residentTeamID) && lease(rent).tenancyId!=null,"Successful retry did not commit tenancy");
            h.assertValueEqual(disk(level).leases.get(key).tenant,team.getId(),"Successful payment did not reach disk");
            h.assertValueEqual(rent.getSecurityProfile().getOwnerID(),actor.getUUID(),"Committed rent lacks its security owner");
        } finally { rent.emptyRentTime(); team.delete(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void failedRenewalRefundsCombinedWalletBankAndPreservesProvenance(GameTestHelper h) throws Exception {
        var rent=rent(h,new BlockPos(2,2,2)); var level=h.getLevel();
        var actor=PublicInteractionGameTests.actor(h,rent.getBlockPos().north());
        var team=RegionTeam.create("renewal_"+UUID.randomUUID(),actor,null);
        rent.refillRentTime(); rent.setResidentTeam(team);
        level.setBlockAndUpdate(rent.getBlockPos().east(),com.ashley.ceconomy.registry.BlockRegistry.BANK.get().defaultBlockState());
        var bank=(BankBlockEntity)level.getBlockEntity(rent.getBlockPos().east()); bank.getCurrencyInventory().setCurrency(1000);
        var wallet=wallet(actor,10); rent.refreshSystemTimeSeconds(); rent.rentExpirySeconds=rent.systemTimeSeconds+1810; rent.markUpdated();
        var old=lease(rent); long expiry=old.expires; var provenance=old.tenancyId; long cost=rent.getCostToRefillRentTime();
        try {
            var throwingBank=new com.ashley.ceconomy.api.currency.inventory.CurrencyInventory(1000) {
                long amount=100; boolean fail=true;
                public long getCurrency() { return amount; }
                public void setCurrency(long value) { amount=value; if(fail) { fail=false; throw new IllegalStateException("Expected bank callback failure"); } }
            };
            boolean callbackFailed=false;
            try { RentPayments.withdraw(wallet,throwingBank,30); }
            catch(IllegalStateException expected) { callbackFailed=true; }
            h.assertTrue(callbackFailed,"Bank callback failure was not exercised");
            h.assertValueEqual(throwingBank.getCurrency(),100L,"Bank callback failure left a partial debit");
            h.assertValueEqual(balance(wallet),10L,"Bank callback failure changed the wallet");
            h.assertTrue(rent.getBank()==bank,"Renewal fixture lacks its connected bank");
            blockWrite(level,"PlotLedger",()-> {
                h.assertTrue(RentPayments.pay(actor,rent)!=null,"Failed renewal reported success");
                h.assertValueEqual(balance(wallet),10L,"Failed renewal consumed wallet currency");
                h.assertValueEqual(bank.getCurrencyInventory().getCurrency(),1000L,"Failed renewal consumed bank currency");
                h.assertTrue(lease(rent)==old && lease(rent).tenancyId.equals(provenance),"Failed renewal changed provenance");
                h.assertValueEqual(rent.rentExpirySeconds,expiry,"Failed renewal changed the deadline");
            });
            h.assertTrue(RentPayments.pay(actor,rent)==null,"Combined renewal retry failed");
            h.assertValueEqual(balance(wallet),0L,"Successful renewal did not use the wallet first");
            h.assertValueEqual(bank.getCurrencyInventory().getCurrency(),1000L-(cost-10),"Successful renewal bank debit is incorrect");
            h.assertValueEqual(lease(rent).tenancyId,provenance,"Renewal created a different tenancy");
            h.assertTrue(rent.rentExpirySeconds>expiry,"Successful renewal did not extend paid time");
        } finally { rent.emptyRentTime(); team.delete(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty",timeoutTicks=100)
    public static void committedPaymentSurvivesDerivedIndexFailureAndRetries(GameTestHelper h) throws Exception {
        var rent=rent(h,new BlockPos(2,2,2)); var level=h.getLevel();
        var actor=PublicInteractionGameTests.actor(h,rent.getBlockPos().north());
        var team=RegionTeam.create("derived_"+UUID.randomUUID(),actor,null); var wallet=wallet(actor,500);
        blockWrite(level,"RegionTeams",()-> {
            h.assertTrue(RentPayments.pay(actor,rent)==null,"Committed canonical lease was reported as a failed payment");
            h.assertValueEqual(balance(wallet),400L,"Committed payment did not charge exactly once");
            h.assertValueEqual(disk(level).leases.get(lease(rent).key()).tenant,team.getId(),"Derived-index failure lost durable tenancy");
        });
        h.runAfterDelay(25,()-> {
            try {
                var teams=new com.google.gson.Gson().fromJson(Files.readString(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cplots/RegionTeams.json")),RegionTeam[].class);
                var saved=Arrays.stream(teams).filter(t->t.getId().equals(team.getId())).findFirst().orElseThrow();
                h.assertValueEqual(saved.getOwnedRentAcceptorPositions().size(),1,"Derived index did not recover");
                h.assertValueEqual(balance(wallet),400L,"Recovery charged a second time");
                rent.emptyRentTime(); team.delete(); h.succeed();
            } catch(Exception failure) { h.fail(failure.toString()); }
        });
    }
    private static void packet(ServerPlayer actor,RentAcceptorPacket packet) {
        var context=(IPayloadContext)Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),new Class<?>[]{IPayloadContext.class},(proxy,method,args)-> {
            if(method.getName().equals("player")) return actor;
            if(method.getName().equals("enqueueWork")) { ((Runnable)args[0]).run(); return CompletableFuture.completedFuture(null); }
            throw new UnsupportedOperationException(method.getName());
        });
        packet.handle(()->new NetworkEvent.Context(context));
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void spectatorPacketsAndDirectPaymentCannotMutateRent(GameTestHelper h) {
        var rent=rent(h,new BlockPos(2,2,2)); var actor=PublicInteractionGameTests.actor(h,rent.getBlockPos().north());
        var team=RegionTeam.create("spectator_"+UUID.randomUUID(),actor,null); var wallet=wallet(actor,500);
        try {
            rent.refillRentTime(); rent.setResidentTeam(team); rent.rentExpirySeconds=rent.systemTimeSeconds+1800; rent.markUpdated();
            var before=rent.saveWithoutMetadata(h.getLevel().registryAccess()); var record=lease(rent);
            actor.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
            packet(actor,new RentAcceptorPacket("payrent",rent.getBlockPos())); packet(actor,new RentAcceptorPacket("stoprent",rent.getBlockPos()));
            h.assertTrue(RentPayments.pay(actor,rent)!=null,"Direct spectator payment bypassed rejection");
            h.assertValueEqual(rent.saveWithoutMetadata(h.getLevel().registryAccess()),before,"Spectator packets changed rent state");
            h.assertValueEqual(balance(wallet),500L,"Spectator payload consumed money"); h.assertTrue(lease(rent)==record,"Spectator payload replaced the lease");
            actor.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            packet(actor,new RentAcceptorPacket("payrent",rent.getBlockPos())); h.assertTrue(balance(wallet)<500,"Normal survival renewal was denied");
            packet(actor,new RentAcceptorPacket("stoprent",rent.getBlockPos())); h.assertTrue(rent.residentTeamID==null,"Normal officer stop was denied");
            actor.gameMode.changeGameModeForPlayer(GameType.SPECTATOR); before=rent.saveWithoutMetadata(h.getLevel().registryAccess()); long remaining=balance(wallet);
            packet(actor,new RentAcceptorPacket("payrent",rent.getBlockPos()));
            h.assertValueEqual(rent.saveWithoutMetadata(h.getLevel().registryAccess()),before,"Spectator began a new tenancy");
            h.assertValueEqual(balance(wallet),remaining,"Spectator new-rental packet consumed money");
        } finally { rent.emptyRentTime(); team.delete(); }
        h.succeed();
    }
    private static BreakDoorGoal goal(Mob mob,BlockPos pos) { return new BreakDoorGoal(mob,d->d==Difficulty.HARD) {{ doorPos=pos; hasDoor=true; }}; }
    private static void door(ServerLevel level,BlockPos pos) {
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),2);
        level.setBlock(pos,Blocks.OAK_DOOR.defaultBlockState(),2);
        level.setBlock(pos.above(),Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void zombieChecksBothDoorHalvesAndRuleChangesDuringBreaking(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,2,3)); var difficulty=level.getDifficulty();
        var grief=level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING); boolean old=grief.get(); grief.set(true,level.getServer()); level.getServer().setDifficulty(Difficulty.HARD,true);
        var mob=EntityType.ZOMBIE.create(level); mob.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-.5);
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1));
        try {
            for(boolean upper:new boolean[]{false,true}) {
                door(level,pos); p.setOffset(new Location(level,0,upper?1:0,0));
                h.assertFalse(CommonHooks.canEntityDestroy(level,pos,mob),"Lower check ignored protected door half");
                h.assertFalse(CommonHooks.canEntityDestroy(level,pos.above(),mob),"Upper check ignored protected door half");
                var goal=goal(mob,pos); goal.start(); for(int i=0;i<240;i++) goal.tick();
                h.assertTrue(level.getBlockState(pos).is(Blocks.OAK_DOOR),"Forced native goal destroyed protected door");
            }
            p.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW; var goal=goal(mob,pos); goal.start();
            for(int i=0;i<239;i++) goal.tick(); p.getRuleSet().ruleSets[0]=RuleOverrideType.PREVENT;
            h.assertFalse(goal.canContinueToUse(),"Goal continued after protection changed"); goal.tick();
            h.assertTrue(level.getBlockState(pos).is(Blocks.OAK_DOOR),"Last-tick protection failed");
            p.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW; goal.tick();
            h.assertTrue(level.getBlockState(pos).isAir(),"Allowed native breaking was denied");
        } finally { PublicInteractionGameTests.remove(p); mob.discard(); grief.set(old,level.getServer()); level.getServer().setDifficulty(difficulty,true); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void nativeDestroyHooksRespectGlobalRulesAndAllowControls(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,2,3)); level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1));
        var wither=EntityType.WITHER.create(level); var dragon=EntityType.ENDER_DRAGON.create(level);
        try {
            for(var mob:List.of(wither,dragon)) {
                h.assertFalse(EventHooks.onEntityDestroyBlock(mob,pos,level.getBlockState(pos)),"Protected native destroy hook was allowed");
                p.getRuleSet().ruleSets[0]=RuleOverrideType.OFF;
                h.assertTrue(EventHooks.onEntityDestroyBlock(mob,pos,level.getBlockState(pos)),"Unrestricted native destroy hook denied");
                p.getRuleSet().ruleSets[0]=RuleOverrideType.PREVENT;
            }
            p.setGlobal(true); h.assertFalse(EventHooks.onEntityDestroyBlock(wither,pos.east(8),Blocks.STONE.defaultBlockState()),"Global breaking rule ignored");
            p.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW; h.assertTrue(EventHooks.onEntityDestroyBlock(wither,pos,level.getBlockState(pos)),"Allowed destruction denied");
        } finally { PublicInteractionGameTests.remove(p); wither.discard(); dragon.discard(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty",timeoutTicks=200)
    public static void fallbackRenameUpdatesLiveClientUnloadedDiskAndSurvivesRestart(GameTestHelper h) {
        SnapshotTestChunks.prepare(h,CHECKPOINT,new BlockPos(2,1,1),()-> {
            var level=h.getLevel(); var previous=RegionTeamHelper.getTeam(TEAM); if(previous!=null) previous.delete();
            level.setBlockAndUpdate(CHECKPOINT,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
            var rent=(RentAcceptorBlockEntity)level.getBlockEntity(CHECKPOINT); rent.onLoad(); rent.fileKey=""; rent.rentType="Residential"; rent.costToFillRentTime=100; rent.maxRentHours=1; rent.markUpdated();
            var actor=PublicInteractionGameTests.actor(h,CHECKPOINT.north()); var team=RegionTeam.create("checkpoint_old",actor,TEAM); wallet(actor,500);
            h.assertTrue(RentPayments.pay(actor,rent)==null,"Checkpoint payment failed");
            var paid=lease(rent); long expiry=paid.expires; var tenancy=paid.tenancyId;
            var far=new PlotLedger.Lease(); far.dimension="minecraft:the_nether"; far.x=12000000; far.y=100; far.z=12000000;
            far.tenant=TEAM; far.tenantName=team.getName(); far.expires=expiry; far.type="Residential"; far.tenancyId=UUID.randomUUID(); PersistentPlots.ledger().leases.put(far.key(),far); PersistentPlots.save();
            var nether=level.getServer().getLevel(Level.NETHER); h.assertFalse(nether.hasChunkAt(PersistentPlots.pos(far)),"Far lease fixture should be unloaded");
            var dispatcher=new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>(); dispatcher.register(net.minecraft.commands.Commands.literal("cplots").then(TeamCommands.team()));
            dispatcher.execute("cplots team rename "+RENAMED,actor.createCommandSourceStack());
            h.assertValueEqual(rent.residentTeamName,RENAMED,"Live rent label stale after command rename");
            var view=new RentAcceptorBlockEntity(CHECKPOINT,rent.getBlockState()); view.handleUpdateTag(rent.getUpdateTag(level.registryAccess()),level.registryAccess());
            h.assertValueEqual(view.residentTeamName,RENAMED,"Client rent label stale after rename");
            h.assertValueEqual(far.tenantName,RENAMED,"Unloaded lease label stale after rename");
            h.assertFalse(nether.hasChunkAt(PersistentPlots.pos(far)),"Rename loaded an unrelated chunk");
            h.assertValueEqual(disk(level).leases.get(far.key()).tenantName,RENAMED,"Unloaded renamed label was not persisted");
            h.assertTrue(paid.expires==expiry && paid.tenancyId.equals(tenancy),"Rename changed deadlines or provenance");
            PersistentPlots.ledger().leases.remove(far.key());
            // A legacy stale label on disk must be reconciled from canonical team identity on the next JVM startup.
            paid.tenantName="legacy_stale_label"; rent.residentTeamName="legacy_stale_label"; rent.setChanged(); PersistentPlots.save();
            var marker=new CompoundTag(); marker.putLong("expires",expiry); marker.putUUID("tenancy",tenancy); NbtIo.writeCompressed(marker,marker(level));
            RegionTeamsFile.save(); level.getServer().saveEverything(true,true,true); h.succeed();
        });
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void ftbPropertyRenameUpdatesLeaseWithoutAPlayerLogin(GameTestHelper h) {
        var rent=rent(h,new BlockPos(2,2,2)); var actor=PublicInteractionGameTests.actor(h,rent.getBlockPos().north());
        var team=RegionTeam.create("ftb_old_"+UUID.randomUUID(),actor,null); rent.refillRentTime(); rent.setResidentTeam(team);
        var assignedSecurity=rent.saveWithoutMetadata(h.getLevel().registryAccess()).getCompound("SecurityProfile");
        h.assertTrue(assignedSecurity.hasUUID("OwnerID") && assignedSecurity.getUUID("OwnerID").equals(actor.getUUID()),"Direct tenant assignment left the serialized security owner stale");
        h.assertValueEqual(assignedSecurity.getString("OwnerName"),team.getName(),"Direct tenant assignment left the serialized security label stale");
        var id=team.getId(); String next="ftb_new_"+UUID.randomUUID().toString().substring(0,8); var before=lease(rent); long expiry=before.expires; var tenancy=before.tenancyId;
        try {
            var party=(dev.ftb.mods.ftbteams.api.Team)Proxy.newProxyInstance(dev.ftb.mods.ftbteams.api.Team.class.getClassLoader(),new Class<?>[]{dev.ftb.mods.ftbteams.api.Team.class},(proxy,method,args)-> switch(method.getName()) {
                case "isPartyTeam" -> true; case "getId","getTeamId" -> id; case "getShortName" -> next;
                case "getMembers" -> Set.of(actor.getUUID()); case "getOwner" -> actor.getUUID();
                default -> throw new UnsupportedOperationException(method.getName());
            });
            dev.ftb.mods.ftbteams.api.event.TeamEvent.PROPERTIES_CHANGED.invoker().accept(new dev.ftb.mods.ftbteams.api.event.TeamPropertiesChangedEvent(party,null));
            h.assertValueEqual(team.getName(),next,"FTB property event did not update mirror team");
            h.assertValueEqual(rent.residentTeamName,next,"FTB event did not update live rent label");
            h.assertValueEqual(lease(rent).tenantName,next,"FTB event did not update lease label");
            h.assertTrue(lease(rent).expires==expiry && lease(rent).tenancyId.equals(tenancy),"FTB rename changed tenancy terms");
        } finally { rent.emptyRentTime(); team.delete(); }
        h.succeed();
    }
}
