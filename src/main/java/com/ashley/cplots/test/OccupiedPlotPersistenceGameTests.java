package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.io.DataInputStream;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("cplots")
@PrefixGameTestTemplate(false)
public final class OccupiedPlotPersistenceGameTests {
    private static CompoundTag original(String id,int x,int y,int z)throws Exception {
        try(var paths=Files.list(Path.of("../porting/legacy-fixtures/chunks"))) {
            for(Path file:paths.toList())try(var in=new DataInputStream(Files.newInputStream(file))){
                for(Tag raw:NbtIo.read(in).getList("block_entities",10)) {
                    CompoundTag tag=(CompoundTag)raw;
                    if(tag.getString("id").equals(id)&&tag.getInt("x")==x&&tag.getInt("y")==y&&tag.getInt("z")==z)return tag.copy();
                }
            }
        }
        throw new IllegalStateException("Copied entity not found");
    }
    @GameTest(templateNamespace="cplots",template="test_empty",timeoutTicks=200)
    public static void occupiedCopiedPlotOwnsRulesTeamsAndTemplatesWithoutMigrator(GameTestHelper helper)throws Exception {
        var pos=helper.absolutePos(new BlockPos(200,5,200));
        var tag=original("calemicrime:region_protector",-123,83,-511);
        var probe=new RegionProtectorBlockEntity(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        probe.setLevel(helper.getLevel()); probe.loadWithComponents(tag,helper.getLevel().registryAccess());
        SnapshotTestChunks.prepare(helper,pos.offset(probe.profile.getOffset().getBlockPos()),probe.profile.getSize().getBlockPos(),
                () -> occupiedScenario(helper));
    }
    private static void occupiedScenario(GameTestHelper helper)throws Exception {
        helper.assertFalse(net.neoforged.fml.ModList.get().isLoaded("blockmigrator"),"Permanent CPlots check depends on BlockMigrator");
        var oldTeams=new ArrayList<>(RegionTeamsFile.teams);
        // The copied plot extends beyond the tiny GameTest template; keep it away from concurrent test structures.
        BlockPos pos=helper.absolutePos(new BlockPos(200,5,200));
        try {
            // The source fixtures are vacant. Construct occupancy only in this
            // isolated copy, using an actual copied team and its existing UUIDs.
            var teamJson=com.google.gson.JsonParser.parseString(Files.readString(Path.of("../porting/legacy-fixtures/RegionTeams.json"))).getAsJsonArray().get(0);
            RegionTeam team=new com.google.gson.Gson().fromJson(teamJson,RegionTeam.class);
            RegionTeamsFile.teams=new ArrayList<>();RegionTeamsFile.teams.add(team);RegionTeamsFile.save();RegionTeamsFile.init();team=RegionTeamsFile.teams.getFirst();
            var owner=FakePlayerFactory.get(helper.getLevel(),new GameProfile(team.getOwnerUUID(),team.getMembers().getFirst().getName()));
            CompoundTag protectorTag=original("calemicrime:region_protector",-123,83,-511);
            CompoundTag rentTag=original("calemicrime:rent_acceptor",-123,84,-511);
            rentTag.putUUID("ResidentTeam",team.getId());rentTag.putString("ResidentTeamName",team.getName());rentTag.putBoolean("IsPlotReset",false);
            rentTag.putInt("ClockVersion",1); rentTag.putLong("SystemTime",System.currentTimeMillis()/1000); rentTag.putLong("LastRentRefreshTime",System.currentTimeMillis()/1000-60);
            helper.getLevel().setBlock(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState(),2);
            helper.getLevel().setBlock(pos.above(),BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState(),2);
            var protector=(RegionProtectorBlockEntity)helper.getLevel().getBlockEntity(pos);
            var rent=(RentAcceptorBlockEntity)helper.getLevel().getBlockEntity(pos.above());
            protector.loadWithComponents(protectorTag,helper.getLevel().registryAccess());rent.loadWithComponents(rentTag,helper.getLevel().registryAccess()); protector.markUpdated(); rent.markUpdated(); protector.onLoad();protector.checkForRentAcceptors();
            helper.assertValueEqual(rent.getResidentTeam().getId(),team.getId(),"Occupied UUID failed to resolve copied team");
            rent.setResidentTeam(team);rent.applySecurityProfile(owner);
            helper.assertValueEqual(rent.getSecurityProfile().getOwnerID(),team.getOwnerUUID(),"Copied team security owner was lost");
            // Exercise real protection decisions on the copied profile; mutations
            // here are deliberate test settings, never changes to source fixtures.
            protector.profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            protector.profile.setPriority(2000);rent.regionRuleSetOverride.ruleSets[0]=RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated(); rent.markUpdated();
            var point=new Location(helper.getLevel(),pos.offset(protector.profile.getOffset().getBlockPos()));
            var outsider=helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            helper.assertTrue(RegionHelper.handleEventCancellation(null,helper.getLevel(),outsider,point,0),"Outsider bypassed occupied plot protection");
            helper.assertFalse(RegionHelper.handleEventCancellation(null,helper.getLevel(),owner,point,0),"Copied team owner lost rent rule override");
            for(int cycle=0;cycle<2;cycle++) {
                CompoundTag protectedSave=protector.saveWithFullMetadata(helper.getLevel().registryAccess());CompoundTag rentSave=rent.saveWithFullMetadata(helper.getLevel().registryAccess());
                RegionTeamsFile.save();RegionTeamsFile.init();
                protector.loadWithComponents(protectedSave,helper.getLevel().registryAccess());rent.loadWithComponents(rentSave,helper.getLevel().registryAccess());protector.checkForRentAcceptors();
                helper.assertValueEqual(rent.residentTeamID,team.getId(),"Occupied UUID changed on reload");
                helper.assertValueEqual(rent.getResidentTeam().getOwnerUUID(),team.getOwnerUUID(),"World-scoped team link failed after file reload");
                helper.assertValueEqual(rent.getSecurityProfile().getOwnerID(),team.getOwnerUUID(),"Security owner changed on reload");
                helper.assertValueEqual(rent.getResidentTeam().getOwnedRentAcceptorPositions().size(),1,"Owned plot index duplicated/lost on reload");
                helper.assertValueEqual(rent.regionProtector,protector,"Adjacent protector link failed");
                helper.assertTrue(RegionHelper.handleEventCancellation(null,helper.getLevel(),outsider,point,0),"Reload lost protector rule");
                helper.assertFalse(RegionHelper.handleEventCancellation(null,helper.getLevel(),owner,point,0),"Reload lost member override");
            }
            BlockPos start=pos.offset(protector.profile.getOffset().getBlockPos()),size=protector.profile.getSize().getBlockPos();
            for(int x=start.getX()>>4;x<=(start.getX()+size.getX()-1)>>4;x++)for(int z=start.getZ()>>4;z<=(start.getZ()+size.getZ()-1)>>4;z++)helper.getLevel().getChunk(x,z);
            helper.getLevel().setBlock(start,Blocks.GOLD_BLOCK.defaultBlockState(),2);
            var root=helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("generated/cplots/structures/plots");Files.createDirectories(root);
            String filename="x"+pos.getX()+"y"+pos.getY()+"z"+pos.getZ()+".nbt";
            Path legacy=root.resolve(filename),source=Path.of("../porting/legacy-fixtures/plots/x-123y83z-511.nbt");Files.copy(source,legacy,StandardCopyOption.REPLACE_EXISTING);
            byte[] originalTemplate=Files.readAllBytes(legacy);
            helper.assertFalse(protector.loadPlot(helper.getLevel()),"Unresolved copied template replaced blocks with air");
            helper.assertTrue(Arrays.equals(originalTemplate,Files.readAllBytes(legacy)),"Rejected copied template was modified");
            helper.assertTrue(helper.getLevel().getBlockState(start).is(Blocks.GOLD_BLOCK),"Rejected reset modified occupied plot");
            Files.delete(legacy);
            // CPlots owns native template persistence after the migrator is gone.
            helper.assertTrue(protector.savePlot(),"Canonical snapshot failed");
            helper.getLevel().setBlock(start,Blocks.DIRT.defaultBlockState(),2);
            var id=ResourceLocation.fromNamespaceAndPath("cplots","plots/minecraft/overworld/"+filename.substring(0,filename.length()-4));
            helper.getLevel().getStructureManager().remove(id);
            Path checkpoint=Path.of("../porting/restart-checkpoint");Files.createDirectories(checkpoint);
            CompoundTag persisted=new CompoundTag();persisted.put("protector",protector.saveWithFullMetadata(helper.getLevel().registryAccess()));persisted.put("rent",rent.saveWithFullMetadata(helper.getLevel().registryAccess()));persisted.putString("snapshot",id.toString());
            try(var out=new java.io.DataOutputStream(Files.newOutputStream(checkpoint.resolve("occupied-plot.nbt")))){NbtIo.write(persisted,out);}
            Files.copy(helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("data/cplots/RegionTeams.json"),checkpoint.resolve("RegionTeams.json"),StandardCopyOption.REPLACE_EXISTING);
            Files.copy(root.resolve("minecraft/overworld/"+filename),checkpoint.resolve("snapshot.nbt"),StandardCopyOption.REPLACE_EXISTING);
            rent.emptyRentTime();
            helper.assertTrue(rent.residentTeamID==null,"Vacated copied rent retained ownership");
            helper.assertTrue(rent.getResidentTeam()==null,"Vacated team still linked");
            helper.assertTrue(protector.loadPlot(helper.getLevel()),"CPlots could not reload its native on-disk reset template");
            helper.assertTrue(helper.getLevel().getBlockState(start).is(Blocks.GOLD_BLOCK),"Native reset template did not restore snapshot");
            helper.succeed();
        } finally {RegionTeamsFile.teams=oldTeams;RegionTeamsFile.save();RegionHelper.allProfiles.remove(new RegionHelper.RegionKey(helper.getLevel().dimension(),pos));}
    }
}
