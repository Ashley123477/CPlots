package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.event.RegionProtectorEvents;
import com.ashley.cplots.registry.BlockRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.Files;
import java.util.UUID;

/** Native snapshot corruption/repair, retry timing and cross-dimension event regressions. */
@GameTestHolder("cplots_third_review") @PrefixGameTestTemplate(false)
public final class ThirdReviewGameTests {
    private static final class Probe extends RegionProtectorBlockEntity {
        int attempts;
        Probe(BlockPos pos) { super(pos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState()); }
        @Override public boolean loadPlot(ServerLevel level) { attempts++; return super.loadPlot(level); }
    }
    private static Probe protector(GameTestHelper h) {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(1,2,1));
        level.setBlockAndUpdate(pos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        var block = new Probe(pos); level.setBlockEntity(block); block.onLoad();
        block.profile.setType(RegionProfile.Type.RESIDENTIAL);
        block.profile.setOffset(new Location(level,2,0,0));
        block.profile.setSize(new Location(level,3,2,2)); block.markUpdated();
        return block;
    }
    private static ResourceLocation id(Probe block) {
        var dimension = block.getLevel().dimension().location(); var pos = block.getBlockPos();
        return ResourceLocation.fromNamespaceAndPath("cplots", "plots/" + dimension.getNamespace() + "/" + dimension.getPath()
                + "/x" + pos.getX() + "y" + pos.getY() + "z" + pos.getZ());
    }
    private static void write(Probe block, CompoundTag tag) {
        try {
            var file = PlotTemplateSafety.file((ServerLevel) block.getLevel(), id(block));
            Files.createDirectories(file.getParent()); NbtIo.writeCompressed(tag, file);
        } catch (Exception error) { throw new RuntimeException(error); }
    }
    private static CompoundTag snapshot(Probe block) {
        var template = new StructureTemplate();
        template.fillFromWorld(block.getLevel(), block.getBlockPos().east(2), new BlockPos(3,2,2), true, Blocks.STRUCTURE_VOID);
        return template.save(new CompoundTag());
    }
    private static CompoundTag empty(CompoundTag valid) {
        var tag = valid.copy(); tag.put("blocks", new ListTag()); tag.put("entities", new ListTag()); return tag;
    }
    private static void intact(GameTestHelper h, BlockPos chest, ArmorStand entity) {
        h.assertValueEqual(((ChestBlockEntity)h.getLevel().getBlockEntity(chest)).getItem(0).getCount(),7,"Rejected snapshot cleared inventory");
        h.assertTrue(entity.isAlive(), "Rejected snapshot killed an existing entity");
        h.assertTrue(h.getLevel().getBlockState(chest.east()).is(Blocks.WATER), "Rejected snapshot cleared water");
    }
    @GameTest(templateNamespace="cplots_third_review", template="test_empty", timeoutTicks=400)
    public static void invalidSnapshotsAreSafeAndAutomaticRepairsResume(GameTestHelper h) {
        var level = h.getLevel(); var block = protector(h); var chest = block.getBlockPos().east(2);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity)level.getBlockEntity(chest)).setItem(0,new ItemStack(Items.DIAMOND,7));
        level.setBlock(chest.east(),Blocks.WATER.defaultBlockState(),2);
        var entity = new ArmorStand(level,chest.getX()+.5,chest.getY(),chest.getZ()+1.5);
        entity.setNoGravity(true); level.addFreshEntity(entity);
        var valid = snapshot(block); var invalid = empty(valid);
        write(block,invalid); h.assertFalse(block.loadPlot(level),"Empty snapshot was accepted"); intact(h,chest,entity);
        var badIndex = valid.copy(); badIndex.getList("blocks",Tag.TAG_COMPOUND).getCompound(0).putInt("state",99999);
        write(block,badIndex); h.assertFalse(block.loadPlot(level),"Invalid palette index was accepted"); intact(h,chest,entity);
        var badPosition = valid.copy(); var position = new ListTag();
        position.add(IntTag.valueOf(3)); position.add(IntTag.valueOf(0)); position.add(IntTag.valueOf(0));
        badPosition.getList("blocks",Tag.TAG_COMPOUND).getCompound(0).put("pos",position);
        write(block,badPosition); h.assertFalse(block.loadPlot(level),"Out-of-bounds block was accepted"); intact(h,chest,entity);
        try { Files.delete(PlotTemplateSafety.file(level,id(block))); } catch(Exception error) { throw new RuntimeException(error); }
        level.getStructureManager().getOrCreate(id(block)).load(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),invalid);
        h.assertFalse(block.loadPlot(level),"Empty cached snapshot bypassed preflight"); intact(h,chest,entity);
        write(block,invalid); h.assertFalse(block.loadPlotAutomatically(level),"Invalid automatic reset succeeded");
        int attempts = block.attempts;
        h.runAfterDelay(120, () -> {
            h.assertFalse(block.loadPlotAutomatically(level),"Unchanged invalid snapshot was accepted");
            h.assertValueEqual(block.attempts,attempts,"Unchanged invalid snapshot was retried");
            write(block,valid);
            h.runAfterDelay(120, () -> {
                h.assertTrue(block.loadPlotAutomatically(level),"Repaired snapshot did not resume automatically");
                h.assertValueEqual(block.attempts,attempts+1,"Repair triggered unexpected attempts");
                h.assertValueEqual(((ChestBlockEntity)level.getBlockEntity(chest)).getItem(0).getCount(),7,"Valid reset lost saved inventory");
                h.assertFalse(entity.isAlive(),"Successful reset retained the old entity");
                h.assertValueEqual(level.getEntitiesOfClass(ArmorStand.class,block.profile.getRegion()).size(),1,"Reset lost or duplicated the saved entity");
                h.succeed();
            });
        });
    }
    @GameTest(templateNamespace="cplots_third_review", template="test_empty", timeoutTicks=400)
    public static void unloadedChunksRetryAfterDelayAndSettingsChangesUnblock(GameTestHelper h) {
        var level = h.getLevel(); var block = protector(h);
        level.setBlockAndUpdate(block.getBlockPos().east(2),Blocks.GOLD_BLOCK.defaultBlockState());
        var valid = snapshot(block); write(block,valid);
        var distant = new BlockPos(500000,100,500000);
        block.profile.setOffset(new Location(level,distant.subtract(block.getBlockPos())));
        h.assertFalse(level.hasChunkAt(distant),"Transient retry fixture was already loaded");
        h.assertFalse(block.loadPlotAutomatically(level),"Reset loaded unavailable chunks");
        int attempts = block.attempts;
        for(int i=0;i<30;i++) block.loadPlotAutomatically(level);
        h.assertValueEqual(block.attempts,attempts,"Transient failure ignored retry delay");
        h.runAfterDelay(110, () -> {
            block.loadPlotAutomatically(level);
            h.assertValueEqual(block.attempts,attempts+1,"Unloaded chunks were permanently suspended");
            block.profile.setOffset(new Location(level,2,0,0));
            block.profile.setSize(new Location(level,2,2,2));
            h.runAfterDelay(110, () -> {
                h.assertFalse(block.loadPlotAutomatically(level),"Size mismatch was accepted");
                block.profile.setSize(new Location(level,3,2,2));
                h.runAfterDelay(110, () -> {
                    h.assertTrue(block.loadPlotAutomatically(level),"Geometry repair did not unblock automatic reset");
                    block.profile.setSize(new Location(level,2,2,2));
                    h.assertFalse(block.loadPlotAutomatically(level),"Size mismatch was accepted");
                    // A manual request bypasses the automatic delay and suspension.
                    block.profile.setSize(new Location(level,3,2,2));
                    h.assertTrue(block.loadPlot(level),"Manual reset remained blocked after geometry repair");
                    h.succeed();
                });
            });
        });
    }
    private static RegionProfile spawnRegion(ServerLevel level, BlockPos pos) {
        var profile = new RegionProfile(level,new Location(level,pos));
        profile.setOffset(new Location(level,BlockPos.ZERO)); profile.setSize(new Location(level,2,2,2));
        profile.setType(RegionProfile.Type.COMMERCIAL); profile.getRuleSet().ruleSets[2]=RegionRuleSet.RuleOverrideType.PREVENT;
        return profile;
    }
    @GameTest(templateNamespace="cplots_third_review", template="test_empty")
    public static void spawnChecksDestinationDimension(GameTestHelper h) {
        var level=h.getLevel(); var nether=level.getServer().getLevel(Level.NETHER); var pos=new BlockPos(700000,100,700000);
        var localKey=new RegionHelper.RegionKey(level.dimension(),pos); var remoteKey=new RegionHelper.RegionKey(nether.dimension(),pos);
        var local=spawnRegion(level,pos); var remote=spawnRegion(nether,pos);
        var player=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"spawn_test"),ClientInformation.createDefault()) {
            @Override public void displayClientMessage(Component message,boolean actionBar) {}
        };
        var events=new RegionProtectorEvents();
        try {
            RegionHelper.allProfiles.put(remoteKey,remote);
            var blocked=new PlayerSetSpawnEvent(player,nether.dimension(),pos,true); events.checkSetSpawn(blocked);
            h.assertTrue(blocked.isCanceled(),"Cross-dimension commercial spawn bypassed protection");
            RegionHelper.allProfiles.remove(remoteKey); RegionHelper.allProfiles.put(localKey,local);
            var allowed=new PlayerSetSpawnEvent(player,nether.dimension(),pos,true); events.checkSetSpawn(allowed);
            h.assertFalse(allowed.isCanceled(),"Current dimension incorrectly blocked a remote destination");
            var sameWorld=new PlayerSetSpawnEvent(player,level.dimension(),pos,false); events.checkSetSpawn(sameWorld);
            h.assertTrue(sameWorld.isCanceled(),"Same-dimension commercial spawn was allowed");
            var clear=new PlayerSetSpawnEvent(player,nether.dimension(),null,false); events.checkSetSpawn(clear);
            h.assertFalse(clear.isCanceled(),"Clearing a spawn was blocked");
            h.succeed();
        } finally { RegionHelper.allProfiles.remove(localKey); RegionHelper.allProfiles.remove(remoteKey); }
    }
}
