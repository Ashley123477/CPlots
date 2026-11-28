package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.file.*;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

@GameTestHolder("cplots_fifth_review") @PrefixGameTestTemplate(false)
public final class FifthReviewGameTests {
    private static final class Operator extends ServerPlayer {
        final List<String> messages=new ArrayList<>();
        Operator(ServerLevel level) { super(level.getServer(),level,new GameProfile(UUID.randomUUID(),"reload_operator"),ClientInformation.createDefault()); }
        @Override public boolean isCreative() { return true; }
        @Override public boolean hasPermissions(int permission) { return true; }
        @Override public void sendSystemMessage(Component message) { messages.add(message.getString()); }
    }
    private static RentAcceptorBlockEntity rent(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(1,2,1));
        h.getLevel().setBlockAndUpdate(pos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent=(RentAcceptorBlockEntity)h.getLevel().getBlockEntity(pos); rent.onLoad(); rent.rentType="Residential"; rent.markUpdated();
        return rent;
    }
    @GameTest(templateNamespace="cplots_fifth_review",template="test_empty",timeoutTicks=150)
    public static void nativeHoppersCannotEditPaletteButOperatorMenuCan(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(1,2,1));
        level.setBlockAndUpdate(pos,BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        var mine=(MineGeneratorBlockEntity)level.getBlockEntity(pos); mine.onLoad(); mine.setGeometry(new BlockPos(10,0,0),new BlockPos(1,1,1),false);
        mine.setItem(0,new ItemStack(Items.STONE,7));
        level.setBlockAndUpdate(pos.above(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.DOWN));
        level.setBlockAndUpdate(pos.below(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST));
        var input=(HopperBlockEntity)level.getBlockEntity(pos.above()); input.setItem(0,new ItemStack(Items.DIRT,4));
        var output=(HopperBlockEntity)level.getBlockEntity(pos.below());
        for(int i=0;i<20;i++) {
            input.setCooldown(0); output.setCooldown(0);
            HopperBlockEntity.pushItemsTick(level,input.getBlockPos(),input.getBlockState(),input);
            HopperBlockEntity.pushItemsTick(level,output.getBlockPos(),output.getBlockState(),output);
        }
        // Hopper minecarts report getLevelY() as entity Y + 0.5; sample the mine, not the input hopper above it.
        var cart=new MinecartHopper(level,pos.getX()+.5,pos.getY()-1.0,pos.getZ()+.5);
        h.assertFalse(HopperBlockEntity.suckInItems(level,cart),"Hopper minecart extracted an operator palette item");
        h.assertTrue(cart.isEmpty() && output.isEmpty(),"Hopper extraction changed the palette");
        h.assertValueEqual(input.getItem(0).getCount(),4,"Hopper inserted a new palette block");
        h.assertValueEqual(mine.getItem(0).getCount(),7,"Hopper changed palette weights");
        h.assertTrue(mine.getItem(1).isEmpty(),"Hopper populated another palette slot");
        for(var face:Direction.values()) h.assertValueEqual(mine.getSlotsForFace(face).length,0,"A palette face exposed automation slots");
        var operator=new Operator(level); operator.setPos(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
        var menu=mine.createMenu(1,operator.getInventory(),operator);
        h.assertTrue(menu!=null && menu.stillValid(operator),"Operator palette menu stopped working");
        h.assertTrue(menu.getSlot(1).mayPlace(new ItemStack(Items.DIRT)),"Operator insertion was blocked with automation");
        menu.getSlot(1).set(new ItemStack(Items.DIRT,3));
        h.assertValueEqual(mine.getItem(1).getCount(),3,"Operator menu failed to edit palette");
        h.assertTrue(menu.getSlot(0).mayPickup(operator),"Operator extraction was blocked");
        h.runAfterDelay(40,()->{
            h.assertValueEqual(mine.getItem(0).getCount(),7,"Native hopper ticking drained palette");
            h.assertValueEqual(mine.getItem(1).getCount(),3,"Native hopper ticking changed edited palette");
            h.assertValueEqual(input.getItem(0).getCount(),4,"Native hopper ticking inserted into palette");
            h.assertTrue(output.isEmpty(),"Native hopper ticking extracted from palette"); h.succeed();
        });
    }
    private static final class CountedLeases extends LinkedHashMap<String,PlotLedger.Lease> {
        int scans;
        CountedLeases(Map<String,PlotLedger.Lease> source) { super(source); }
        @Override public Collection<PlotLedger.Lease> values() { scans++; return super.values(); }
    }
    private static void checkLoadBatch(GameTestHelper h,RentAcceptorBlockEntity rent,CountedLeases leases) {
        long epoch=PersistentPlots.epoch(); PersistentPlots.expire(); int before=leases.scans;
        for(int i=0;i<1000;i++) PersistentPlots.loadRent(rent);
        long allowed=Math.max(0,PersistentPlots.epoch()-epoch);
        h.assertTrue(leases.scans-before<=allowed,"Acceptor loading repeated full expiry scans within a checked tick/second");
    }
    @GameTest(templateNamespace="cplots_fifth_review",template="test_empty",timeoutTicks=100)
    public static void acceptorLoadsShareExpiryPassAndStillReleaseExpiredRent(GameTestHelper h) {
        var rent=rent(h); var team=RegionTeam.create("load_"+UUID.randomUUID(),h.makeMockPlayer(GameType.SURVIVAL),null);
        rent.refillRentTime(); rent.setResidentTeam(team);
        var counted=new CountedLeases(PersistentPlots.ledger().leases); PersistentPlots.ledger().leases=counted;
        checkLoadBatch(h,rent,counted);
        h.runAfterDelay(1,()->{
            try {
                checkLoadBatch(h,rent,counted);
                UUID tenancy=PersistentPlots.ledger().leases.get(PersistentPlots.key(h.getLevel(),rent.getBlockPos())).tenancyId;
                rent.rentExpirySeconds=PersistentPlots.now()-1; rent.markUpdated(); PersistentPlots.loadRent(rent);
                h.assertTrue(rent.residentTeamID==null,"Pending expiry was skipped while sharing scans");
                h.assertTrue(PersistentPlots.ledger().endedTenancies.contains(tenancy),"Expiry did not record security release");
                team.delete(); h.succeed();
            } finally { PersistentPlots.ledger().leases=new LinkedHashMap<>(counted); }
        });
    }
    private static String definitions(String type,long cost) {
        return "{\"reload_fixture\":{\"rentType\":\""+type+"\",\"rentTimeHours\":1,\"rentCost\":"+cost+",\"autoReset\":false,\"resetTimeSeconds\":60}}";
    }
    private static int command(GameTestHelper h,Operator operator) {
        try { return h.getLevel().getServer().getCommands().getDispatcher().execute("cplots reload",operator.createCommandSourceStack().withPermission(2)); }
        catch(Exception error) { throw new RuntimeException(error); }
    }
    private static void rejected(GameTestHelper h,Operator operator,Path cache,byte[] previousCache) throws Exception {
        var types=RentAcceptorTypesFile.list; var limits=PlotBlockPlaceLimitFile.list; var entries=PlotsFile.list;
        long revision=PlotsFile.revision; operator.messages.clear();
        h.assertValueEqual(command(h,operator),0,"Invalid configuration reported command success");
        h.assertTrue(operator.messages.stream().anyMatch(message->message.contains("reload failed")),"Reload failure was not reported to operator");
        h.assertTrue(types==RentAcceptorTypesFile.list && limits==PlotBlockPlaceLimitFile.list && entries==PlotsFile.list,
                "Failed reload partially published configuration");
        h.assertValueEqual(PlotsFile.revision,revision,"Failed reload changed active revision");
        if(previousCache!=null) h.assertTrue(Arrays.equals(previousCache,Files.readAllBytes(cache)),"Failed reload replaced valid cache");
    }
    @GameTest(templateNamespace="cplots_fifth_review",template="test_empty",timeoutTicks=400)
    public static void generalReloadStagesConfigurationAndReportsFailures(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var config=Path.of(CPlotsRef.CONFIG_DIR);
        var typeFile=config.resolve("RentAcceptorTypes.json"); var limitsFile=config.resolve("PlotBlockPlaceLimit.json");
        var local=config.resolve("Plots.json"); var cache=config.resolve("Plots.last-valid.json");
        var originals=new LinkedHashMap<Path,byte[]>();
        for(var file:List.of(typeFile,limitsFile,local,cache)) originals.put(file,Files.exists(file)?Files.readAllBytes(file):null);
        boolean remote=CPlotsConfig.COMMON.plotSheetEnabled.get(); CPlotsConfig.COMMON.plotSheetEnabled.set(false);
        var operator=new Operator(level); var rent=rent(h);
        var team=RegionTeam.create("reload_"+UUID.randomUUID(),h.makeMockPlayer(GameType.SURVIVAL),null);
        rent.maxRentHours=8; rent.costToFillRentTime=321; rent.refillRentTime(); rent.setResidentTeam(team);
        long expiry=rent.rentExpirySeconds; var teams=RegionTeamsFile.teams; var players=PlayerDataFile.playerDataList;
        try {
            Files.writeString(typeFile,"{\"Residential\":3,\"Commercial\":2}");
            Files.writeString(limitsFile,"[{\"block\":\"minecraft:stone\",\"limit\":999,\"blockCountToIncreaseLimit\":0}]");
            Files.writeString(local,definitions("Commercial",10));
            h.assertValueEqual(command(h,operator),1,"Valid baseline reload failed"); var previousCache=Files.readAllBytes(cache);
            Files.writeString(typeFile,"{\"Residential\":7}");
            rejected(h,operator,cache,previousCache); // Removing a still-used type must not expose the 100 fallback limit.
            h.assertValueEqual(RentAcceptorTypesFile.getLimit("Commercial"),2,"Failed reload changed removed type's limit");
            Files.writeString(typeFile,"{\"Residential\":-1}"); rejected(h,operator,cache,previousCache);
            Files.writeString(typeFile,"{\"Residential\":7,\"Commercial\":8}");
            Files.writeString(limitsFile,"[{\"block\":\"missing_mod:block\",\"limit\":5,\"blockCountToIncreaseLimit\":0}]");
            rejected(h,operator,cache,previousCache);
            Files.writeString(limitsFile,"[{\"block\":\"minecraft:stone\",\"limit\":55,\"blockCountToIncreaseLimit\":0}]");
            Files.writeString(local,"{invalid}"); rejected(h,operator,cache,previousCache);
            Files.writeString(local,definitions("Commercial",20));
            var backup=cache.resolveSibling("fifth-review-cache-backup.json"); Files.move(cache,backup,StandardCopyOption.REPLACE_EXISTING);
            Files.createDirectory(cache);
            try { rejected(h,operator,cache,null); h.assertTrue(Files.isDirectory(cache),"Failed cache commit changed obstruction"); }
            finally { Files.delete(cache); Files.move(backup,cache,StandardCopyOption.REPLACE_EXISTING); }
            h.assertTrue(Arrays.equals(previousCache,Files.readAllBytes(cache)),"Failed cache write lost previous bytes");
            h.assertValueEqual(command(h,operator),1,"Repaired configuration did not reload");
            h.assertValueEqual(RentAcceptorTypesFile.getLimit("Commercial"),8,"Successful reload did not publish new limits");
            h.assertValueEqual(PlotsFile.list.get("reload_fixture").getRentCost(),20L,"Successful reload did not publish definitions");
            h.assertValueEqual(PlotBlockPlaceLimitFile.getEntry(Blocks.STONE).getLimit(1),55L,"Placement limit did not publish with definitions");
            CPlotsConfig.COMMON.plotSheetEnabled.set(true); Files.writeString(local,"{invalid}");
            h.assertValueEqual(command(h,operator),1,"Remote general reload did not use its valid cached snapshot");
            CPlotsConfig.COMMON.plotSheetEnabled.set(false); Files.writeString(local,definitions("Commercial",20));
            // Hold the old I/O executor so a queued async reload cannot race a successful configuration transaction.
            var executorField=PlotsFile.class.getDeclaredField("executor"); executorField.setAccessible(true);
            var oldExecutor=(ExecutorService)executorField.get(null);
            var started=new CountDownLatch(1); var release=new CountDownLatch(1);
            oldExecutor.submit(()->{ started.countDown(); try { release.await(); } catch(InterruptedException interrupted) { Thread.currentThread().interrupt(); } });
            h.assertTrue(started.await(2,TimeUnit.SECONDS),"Could not hold isolated definition executor");
            try {
                PlotsFile.reload(level.getServer(),message->{});
                Files.writeString(typeFile,"{\"Residential\":7}"); Files.writeString(local,definitions("Residential",30));
                h.assertValueEqual(command(h,operator),1,"Valid combined type/definition change failed");
            } finally { release.countDown(); }
            long revision=PlotsFile.revision;
            h.assertTrue(oldExecutor.isShutdown(),"Configuration reload retained obsolete async executor");
            h.runAfterDelay(5,()->{
                h.assertValueEqual(PlotsFile.revision,revision,"Obsolete async result published after configuration reload");
                PlotsFile.reload(level.getServer(),message->{});
                h.succeedWhen(()->{
                    h.assertTrue(PlotsFile.revision>revision,"New async reload did not complete after executor replacement");
                    h.assertTrue(PlotsFile.list.get("reload_fixture").getRentType().equals("Residential"),"Old type snapshot overwrote combined reload");
                    h.assertTrue(RegionTeamsFile.teams==teams && PlayerDataFile.playerDataList==players,"Configuration reload replaced world ownership objects");
                    h.assertTrue(rent.getResidentTeam()==team && rent.rentExpirySeconds==expiry && rent.costToFillRentTime==321 && rent.maxRentHours==8,
                            "Configuration reload changed occupied rent terms or ownership");
                    restore(originals,remote); rent.emptyRentTime(); team.delete();
                });
            });
        } catch(Throwable error) { restore(originals,remote); throw error; }
    }
    private static void restore(Map<Path,byte[]> originals,boolean remote) {
        try {
            for(var entry:originals.entrySet()) {
                if(entry.getValue()==null) Files.deleteIfExists(entry.getKey()); else Files.write(entry.getKey(),entry.getValue());
            }
            CPlotsConfig.COMMON.plotSheetEnabled.set(remote);
            if(!PlotsFile.reloadConfiguration(message->{})) throw new IllegalStateException("Could not restore isolated configuration");
        } catch(Exception error) { throw new RuntimeException(error); }
    }
}
