package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.io.DataInputStream;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("cplots")
@PrefixGameTestTemplate(false)
public final class LegacyPlotSaveGameTests {
    private record Sample(CompoundTag entity, int dataVersion) {}
    private static List<Sample> copiedEntities(String id) {
        List<Sample> result = new ArrayList<>();
        try (var files = Files.list(Path.of("../porting/legacy-fixtures/chunks"))) {
            for (Path file : files.sorted().toList()) {
                try (var input = new DataInputStream(Files.newInputStream(file))) {
                    CompoundTag chunk = NbtIo.read(input);
                    for (Tag raw : chunk.getList("block_entities", Tag.TAG_COMPOUND)) {
                        CompoundTag entity = (CompoundTag) raw;
                        if (entity.getString("id").equals(id)) result.add(new Sample(entity, chunk.getInt("DataVersion")));
                    }
                }
            }
        } catch (Exception error) { throw new IllegalStateException("Cannot read isolated original NBT fixtures", error); }
        if (result.isEmpty()) throw new IllegalStateException("No copied fixtures for " + id);
        return result;
    }
    private static BlockPos position(CompoundTag tag) { return new BlockPos(tag.getInt("x"),tag.getInt("y"),tag.getInt("z")); }
    private static BlockPos vector(CompoundTag tag, String key) {
        CompoundTag v=tag.getCompound(key); return new BlockPos(v.getInt("locX"),v.getInt("locY"),v.getInt("locZ"));
    }
    private static MineGeneratorBlockEntity loadMine(GameTestHelper helper, CompoundTag tag) {
        var mine=new MineGeneratorBlockEntity(position(tag),BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        mine.setLevel(helper.getLevel()); mine.loadWithComponents(tag,helper.getLevel().registryAccess()); return mine;
    }
    @GameTest(templateNamespace="cplots",template="test_empty")
    public static void copiedOriginalMineGeometryAndCanonicalRoundTrip(GameTestHelper helper) {
        var samples=copiedEntities("calemicrime:mine_generator");
        helper.assertValueEqual(samples.size(),5,"Copied mine fixture census changed");
        for (Sample sample:samples) {
            CompoundTag tag=sample.entity.copy(); tag.remove("Items"); // Geometry audit retains raw original coordinate types.
            var mine=loadMine(helper,tag); BlockPos offset=vector(tag,"RegionOffset"),size=vector(tag,"RegionEdge");
            helper.assertValueEqual(mine.getRegionOffset(),offset,"Original offset changed at "+position(tag));
            helper.assertValueEqual(mine.getRegionSize(),size,"RegionEdge was not preserved as dimensions");
            helper.assertValueEqual(mine.hasOuterLayer(),tag.getBoolean("HasOuterLayer"),"Legacy shell flag changed");
            BlockPos start=position(tag).offset(offset),end=start.offset(size); AABB box=mine.getRegion();
            helper.assertValueEqual(box,new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(start),net.minecraft.world.phys.Vec3.atLowerCornerOf(end)),"Original end-exclusive bounds changed");
            helper.assertTrue(box.contains(start.getX(),start.getY(),start.getZ()),"Start excluded");
            helper.assertFalse(box.contains(end.getX(),start.getY(),start.getZ()),"Exclusive X edge included");
            helper.assertFalse(box.contains(start.getX(),end.getY(),start.getZ()),"Exclusive Y edge included");
            helper.assertFalse(box.contains(start.getX(),start.getY(),end.getZ()),"Exclusive Z edge included");
            CompoundTag saved=mine.saveWithFullMetadata(helper.getLevel().registryAccess());
            helper.assertFalse(saved.contains("RegionEdge")||saved.contains("RegionOffset")||saved.contains("HasOuterLayer"),"Canonical save retained legacy fields");
            var reload=loadMine(helper,saved);
            helper.assertValueEqual(reload.getRegion(),box,"Canonical reload converted geometry twice");
            helper.assertValueEqual(reload.getRemainingTimeToFill(),tag.getInt("Time"),"Countdown changed");
        }
        helper.succeed();
    }
    @GameTest(templateNamespace="cplots",template="test_empty")
    public static void all34AuditedGeometryRecordsPreserveAxisOrder(GameTestHelper helper) throws Exception {
        var records=com.google.gson.JsonParser.parseString(Files.readString(Path.of("../porting/legacy-fixtures/all-34-geometries.json"))).getAsJsonArray();
        helper.assertValueEqual(records.size(),34,"Original geometry census changed");
        for(var record:records) {
            CompoundTag tag=TagParser.parseTag(record.getAsJsonObject().getAsJsonObject("entity").toString()); tag.remove("Items"); tag.putBoolean("HasOuterLayer",record.getAsJsonObject().getAsJsonObject("entity").get("HasOuterLayer").getAsInt()!=0);
            var mine=loadMine(helper,tag); BlockPos start=position(tag).offset(vector(tag,"RegionOffset")),end=start.offset(vector(tag,"RegionEdge"));
            helper.assertValueEqual(mine.getRegion(),new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(start),net.minecraft.world.phys.Vec3.atLowerCornerOf(end)),"Audited mine axis order/bounds changed at "+position(tag));
            helper.assertValueEqual(mine.hasOuterLayer(),tag.getBoolean("HasOuterLayer"),"Audited shell flag changed");
        }
        helper.succeed();
    }
    @GameTest(templateNamespace="cplots",template="test_empty")
    public static void modernFieldsOverrideLegacyPerAxisIncludingZeroAndFalse(GameTestHelper helper) {
        CompoundTag tag=copiedEntities("calemicrime:mine_generator").getFirst().entity.copy(); tag.remove("Items");
        tag.putInt("RegionOffsetX",0); tag.putInt("RegionOffsetY",-7); tag.putInt("RegionSizeX",0); tag.putInt("RegionSizeZ",5);
        tag.putBoolean("OuterLayer",false); tag.putBoolean("HasOuterLayer",true);
        var mine=loadMine(helper,tag);
        helper.assertValueEqual(mine.getRegionOffset(),new BlockPos(0,-7,vector(tag,"RegionOffset").getZ()),"Modern zero/negative offsets lost");
        helper.assertValueEqual(mine.getRegionSize(),new BlockPos(0,vector(tag,"RegionEdge").getY(),5),"Modern zero size or per-axis precedence lost");
        helper.assertFalse(mine.hasOuterLayer(),"Modern false overridden by legacy true");
        helper.assertFalse(mine.resetMine(),"Zero-size mine generated blocks");
        CompoundTag canonical=mine.saveWithFullMetadata(helper.getLevel().registryAccess());
        // A migrator may retain legacy tags as evidence. Even contradictory old tags must not win.
        canonical.put("RegionOffset",tag.getCompound("RegionOffset").copy()); canonical.put("RegionEdge",tag.getCompound("RegionEdge").copy()); canonical.putBoolean("HasOuterLayer",true);
        var again=loadMine(helper,canonical);
        helper.assertValueEqual(again.getRegion(),mine.getRegion(),"Conversion was applied twice");
        helper.assertFalse(again.hasOuterLayer(),"Second load re-enabled shell"); helper.succeed();
    }
    @GameTest(templateNamespace="cplots",template="test_empty")
    public static void copiedWoodPalettePreservesSlotsCountsAndWeightedGeneration(GameTestHelper helper) {
        Sample sample=copiedEntities("calemicrime:mine_generator").stream().filter(s->s.entity.getInt("z")==-199).findFirst().orElseThrow();
        CompoundTag tag;
        try(var input=new DataInputStream(Files.newInputStream(Path.of("../porting/legacy-fixtures/mapped/negative-offset-runtime-after.nbt")))) { tag=NbtIo.read(input); } catch(Exception error) { throw new IllegalStateException(error); }
        var mine=loadMine(helper,tag);
        for (Tag raw:sample.entity.getList("Items",Tag.TAG_COMPOUND)) {
            CompoundTag item=(CompoundTag)raw; int slot=item.getByte("Slot")&255;
            helper.assertValueEqual(mine.getItem(slot).getCount(),item.getInt("Count"),"Copied original stack count lost");
            helper.assertValueEqual(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(mine.getItem(slot).getItem()).toString(),item.getString("id"),"Copied original slot item changed");
        }
        helper.assertTrue(mine.getItem(26).isEmpty(),"Empty palette slot populated");
        CompoundTag saved=mine.saveWithFullMetadata(helper.getLevel().registryAccess()); var reload=loadMine(helper,saved);
        helper.assertValueEqual(reload.getItem(1).getCount(),mine.getItem(1).getCount(),"Canonical inventory round trip changed weights");
        // Derive small asymmetric test regions from the copied palette. Use a high
        // weight ratio to prove counts, rather than slots, select the interior.
        // Keep the negative region clear of neighboring GameTest control blocks, which mines deliberately skip.
        BlockPos pos=helper.absolutePos(new BlockPos(-200,10,-200));
        helper.getLevel().setBlock(pos,BlockRegistry.MINE_GENERATOR.get().defaultBlockState(),2);
        mine=(MineGeneratorBlockEntity)helper.getLevel().getBlockEntity(pos);
        mine.loadWithComponents(tag,helper.getLevel().registryAccess());
        for(boolean shell:new boolean[]{false,true}) {
            mine.setRegionOffset(new com.ashley.cplots.api.Location(helper.getLevel(),-9,-3,-7));
            mine.setRegionSize(new com.ashley.cplots.api.Location(helper.getLevel(),5,3,7)); mine.setHasOuterLayer(shell);
            mine.setItem(0,new ItemStack(Items.STRIPPED_ACACIA_WOOD,3)); mine.setItem(1,new ItemStack(Items.ACACIA_PLANKS,61));
            BlockPos start=pos.offset(mine.getRegionOffset());
            for(int x=start.getX()>>4;x<=(start.getX()+4)>>4;x++) for(int z=start.getZ()>>4;z<=(start.getZ()+6)>>4;z++) helper.getLevel().getChunk(x,z);
            for(var cell:BlockPos.betweenClosed(start,start.offset(4,2,6))) helper.getLevel().setBlock(cell,Blocks.AIR.defaultBlockState(),2);
            BlockPos outside=start.offset(5,0,0); helper.getLevel().setBlock(outside,Blocks.GOLD_BLOCK.defaultBlockState(),2);
            long seed=9234; helper.getLevel().random.setSeed(seed); var expected=RandomSource.create(seed);
            helper.assertTrue(mine.resetMine(),"Legacy palette could not refill derived negative-offset region");
            for(int x=0;x<5;x++) for(int y=0;y<3;y++) for(int z=0;z<7;z++) {
                boolean boundary=x==0||x==4||y==0||y==2||z==0||z==6;
                Block block=shell&&boundary ? Blocks.STRIPPED_ACACIA_WOOD : shell ? Blocks.ACACIA_PLANKS
                        : expected.nextInt(64)<3 ? Blocks.STRIPPED_ACACIA_WOOD : Blocks.ACACIA_PLANKS;
                helper.assertTrue(helper.getLevel().getBlockState(start.offset(x,y,z)).is(block),"Shell/weighted block differs at "+x+","+y+","+z);
            }
            helper.assertTrue(helper.getLevel().getBlockState(outside).is(Blocks.GOLD_BLOCK),"Exclusive boundary overwritten");
            helper.assertValueEqual(mine.getItem(0).getCount(),3,"Shell weight consumed"); helper.assertValueEqual(mine.getItem(1).getCount(),61,"Interior weight consumed");
        }
        helper.succeed();
    }
    @GameTest(templateNamespace="cplots",template="test_empty")
    public static void copiedProtectorsAndRentAcceptorsRetainExistingSchemas(GameTestHelper helper) {
        for(Sample sample:copiedEntities("calemicrime:region_protector")) {
            CompoundTag tag=sample.entity; var block=new RegionProtectorBlockEntity(position(tag),BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            block.setLevel(helper.getLevel()); block.loadWithComponents(tag,helper.getLevel().registryAccess());
            helper.assertValueEqual(block.profile.getOffset().getBlockPos(),vector(tag,"RegionOffset"),"Protector offset changed");
            helper.assertValueEqual(block.profile.getSize().getBlockPos(),vector(tag,"RegionEdge"),"Protector size changed");
            CompoundTag saved=block.saveWithoutMetadata(helper.getLevel().registryAccess());
            for(String field:List.of("RegionOffset","RegionEdge","RegionRuleSet","Priority","Global","regionType","LastSaveTime")) helper.assertValueEqual(saved.get(field),tag.get(field),"Protector field changed: "+field);
        }
        for(Sample sample:copiedEntities("calemicrime:rent_acceptor")) {
            CompoundTag tag=sample.entity.copy(); var block=new RentAcceptorBlockEntity(position(tag),BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
            block.setLevel(helper.getLevel()); block.loadWithComponents(tag,helper.getLevel().registryAccess());
            CompoundTag saved=block.saveWithoutMetadata(helper.getLevel().registryAccess());
            for(String field:List.of("RegionRuleSet","DirtyDate","ResidentTeamName","RentType","CostToFillRentTime","IsPlotReset","AutoPlotReset","PlotResetTime","FileKey")) helper.assertValueEqual(saved.get(field),tag.get(field),"Rent field changed: "+field);
            helper.assertValueEqual(block.maxRentHours,tag.getFloat("MaxRentTime"),"Legacy integer rent hours did not convert to float");
            helper.assertValueEqual(block.getRemainingRentSeconds(),0,"Obsolete clock unexpectedly recovered rent");
            if(tag.hasUUID("ResidentTeam")) helper.assertValueEqual(saved.getUUID("ResidentTeam"),tag.getUUID("ResidentTeam"),"Resident team UUID changed");
            helper.assertValueEqual(saved.getInt("ClockVersion"),2,"Rent clock not canonical");
        }
        helper.succeed();
    }
}
