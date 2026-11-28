package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.helper.RegionHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.io.*;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("cplots_restart")
@PrefixGameTestTemplate(false)
public final class RestartPersistenceGameTests {
    private static CompoundTag read(Path file)throws Exception {try(var in=new DataInputStream(Files.newInputStream(file))){return NbtIo.read(in);}}
    private static BlockPos pos(CompoundTag tag){return new BlockPos(tag.getInt("x"),tag.getInt("y"),tag.getInt("z"));}
    @GameTest(templateNamespace="cplots_restart",template="test_empty",timeoutTicks=200)
    public static void previousServerNativeSavesReloadWithoutMigrator(GameTestHelper helper)throws Exception {
        var data=read(Path.of("../porting/restart-checkpoint/occupied-plot.nbt")); var tag=data.getCompound("protector");
        var probe=new RegionProtectorBlockEntity(pos(tag),BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        probe.setLevel(helper.getLevel()); probe.loadWithComponents(tag,helper.getLevel().registryAccess());
        SnapshotTestChunks.prepare(helper,pos(tag).offset(probe.profile.getOffset().getBlockPos()),probe.profile.getSize().getBlockPos(),
                () -> restartScenario(helper));
    }
    private static void restartScenario(GameTestHelper helper)throws Exception {
        helper.assertFalse(net.neoforged.fml.ModList.get().isLoaded("blockmigrator"),"Restart still depends on migrator");
        Path checkpoint=Path.of("../porting/restart-checkpoint");
        for(String name:new String[]{"shell","negative-offset"}) {
            CompoundTag tag=read(checkpoint.resolve(name+"-mine.nbt"));
            var mine=new MineGeneratorBlockEntity(pos(tag),BlockRegistry.MINE_GENERATOR.get().defaultBlockState());mine.setLevel(helper.getLevel());mine.loadWithComponents(tag,helper.getLevel().registryAccess());
            helper.assertFalse(mine.hasUnresolvedInventory(),"Restart lost target item registrations");
            CompoundTag next=mine.saveWithFullMetadata(helper.getLevel().registryAccess());
            for(String key:new String[]{"Items","Time","OuterLayer","RegionOffsetX","RegionOffsetY","RegionOffsetZ","RegionSizeX","RegionSizeY","RegionSizeZ"})helper.assertValueEqual(next.get(key),tag.get(key),"Restart changed native mine field "+key);
        }
        var oldTeams=new ArrayList<>(RegionTeamsFile.teams);
        Path teamFile=helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("data/cplots/RegionTeams.json");byte[] oldTeamFile=Files.readAllBytes(teamFile);
        CompoundTag data=read(checkpoint.resolve("occupied-plot.nbt")),pt=data.getCompound("protector"),rt=data.getCompound("rent");BlockPos protectorPos=pos(pt),rentPos=pos(rt);
        try {
            Files.copy(checkpoint.resolve("RegionTeams.json"),teamFile,StandardCopyOption.REPLACE_EXISTING);RegionTeamsFile.init();
            helper.getLevel().getChunkAt(protectorPos);helper.getLevel().getChunkAt(rentPos);
            helper.getLevel().setBlock(protectorPos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState(),2);helper.getLevel().setBlock(rentPos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState(),2);
            var protector=(RegionProtectorBlockEntity)helper.getLevel().getBlockEntity(protectorPos);var rent=(RentAcceptorBlockEntity)helper.getLevel().getBlockEntity(rentPos);
            protector.loadWithComponents(pt,helper.getLevel().registryAccess());rent.loadWithComponents(rt,helper.getLevel().registryAccess());protector.onLoad();protector.checkForRentAcceptors();
            helper.assertValueEqual(rent.residentTeamID,rt.getUUID("ResidentTeam"),"Restart lost occupied UUID");helper.assertTrue(rent.getResidentTeam()!=null,"Restart did not resolve native team data");
            helper.assertValueEqual(rent.getSecurityProfile().getOwnerID(),rent.getResidentTeam().getOwnerUUID(),"Restart lost team security owner");helper.assertValueEqual(rent.getResidentTeam().getOwnedRentAcceptorPositions().size(),1,"Restart lost owned plot index");
            helper.assertValueEqual(rent.regionProtector,protector,"Restart failed adjacent protector link");
            var outsider=helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);var location=new Location(helper.getLevel(),protectorPos.offset(protector.profile.getOffset().getBlockPos()));
            helper.assertTrue(RegionHelper.handleEventCancellation(null,helper.getLevel(),outsider,location,0),"Restart lost protector rule");
            ResourceLocation id=ResourceLocation.parse(data.getString("snapshot"));Path target=helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("generated").resolve(id.getNamespace()).resolve("structures").resolve(id.getPath()+".nbt");Files.createDirectories(target.getParent());Files.copy(checkpoint.resolve("snapshot.nbt"),target,StandardCopyOption.REPLACE_EXISTING);helper.getLevel().getStructureManager().remove(id);
            var size=protector.profile.getSize().getBlockPos();BlockPos start=protectorPos.offset(protector.profile.getOffset().getBlockPos());
            for(int x=start.getX()>>4;x<=(start.getX()+size.getX()-1)>>4;x++)for(int z=start.getZ()>>4;z<=(start.getZ()+size.getZ()-1)>>4;z++)helper.getLevel().getChunk(x,z);
            helper.getLevel().setBlock(start,Blocks.DIRT.defaultBlockState(),2);rent.emptyRentTime();
            helper.assertTrue(protector.loadPlot(helper.getLevel()),"Restart could not read native reset snapshot");helper.assertTrue(helper.getLevel().getBlockState(start).is(Blocks.GOLD_BLOCK),"Restart reset restored wrong block");
            helper.succeed();
        } finally {Files.write(teamFile,oldTeamFile);RegionTeamsFile.teams=oldTeams;RegionHelper.allProfiles.remove(new RegionHelper.RegionKey(helper.getLevel().dimension(),protectorPos));}
    }
}
