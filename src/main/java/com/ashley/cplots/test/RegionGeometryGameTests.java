package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.packet.PacketAccess;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;

@GameTestHolder("cplots_geometry") @PrefixGameTestTemplate(false)
public final class RegionGeometryGameTests {
    @GameTest(templateNamespace="cplots_geometry",template="test_empty",timeoutTicks=200)
    public static void copiedRegionsSurviveCaptureUnloadAndRestart(GameTestHelper h) throws Exception {
        Gson gson = new Gson();
        var fixture = gson.fromJson(Files.readString(Path.of(System.getProperty("cplots.geometryFixture"))), PlotLedger.class);
        var level = h.getLevel();
        var imported = new PlotLedger();
        var index = Class.forName("com.ashley.cplots.persistence.PlotBootstrap").getDeclaredMethod("index",net.minecraft.server.MinecraftServer.class,PlotLedger.class);
        index.setAccessible(true);
        index.invoke(null,level.getServer(),imported);
        int count = 0;
        for (var entry : fixture.regions.entrySet()) {
            var r = entry.getValue();
            PersistentPlots.validateRegion(entry.getKey(),r);
            var size = new BlockPos(r.sizeX,r.sizeY,r.sizeZ);
            h.assertTrue(PacketAccess.validGeometry(level,PersistentPlots.pos(r),new BlockPos(r.offsetX,r.offsetY,r.offsetZ),size),"Editing rejects copied geometry: "+r.key());
            if ((long)r.sizeX*r.sizeY*r.sizeZ <= 1_000_000) continue;
            count++;
            h.assertTrue(gson.toJson(r).equals(gson.toJson(imported.regions.get(r.key()))),"Native census disagrees with copied ledger: "+r.key());
            h.assertFalse(PacketAccess.validOperationRegion(size),"Mine work cap removed");
            h.assertFalse(level.hasChunkAt(PersistentPlots.pos(r)),"Reference chunk unexpectedly loaded");
            PersistentPlots.ledger().regions.put(r.key(),r);
        }
        h.assertValueEqual(count,5,"Expected exactly five formerly rejected regions");
        PersistentPlots.save();
        PersistentPlots.start(level.getServer());
        for (var r : fixture.regions.values()) {
            if ((long)r.sizeX*r.sizeY*r.sizeZ <= 1_000_000) continue;
            String before = gson.toJson(r);
            var block = new RegionProtectorBlockEntity(PersistentPlots.pos(r),BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            block.setLevel(level);
            PersistentPlots.loadProtector(block);
            var nativeCopy = new RegionProtectorBlockEntity(PersistentPlots.pos(r),BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            nativeCopy.setLevel(level);
            nativeCopy.loadWithComponents(block.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
            PersistentPlots.captureProtector(nativeCopy);
            PersistentPlots.captureProtector(block);
            block.setRemoved();
            h.assertTrue(before.equals(gson.toJson(PersistentPlots.ledger().regions.get(r.key()))),"Capture/unload altered region or association");
            var point = new Location(level,r.x+r.offsetX,r.y+r.offsetY,r.z+r.offsetZ);
            h.assertTrue(RegionHelper.resolveRule(point,null,5)==RegionRuleSet.RuleOverrideType.ALLOW,"Unloaded region lost original PVP rule");
            var mine = new MineGeneratorBlockEntity(PersistentPlots.pos(r),BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
            mine.setLevel(level);
            h.assertFalse(mine.setGeometry(new BlockPos(r.offsetX,r.offsetY,r.offsetZ),new BlockPos(r.sizeX,r.sizeY,r.sizeZ),false),"Oversized mine accepted");
            // Exercise snapshot/reset cap with a rentable type; original protection record stays unchanged.
            block.profile.setType(com.ashley.cplots.api.util.RegionProfile.Type.COMMERCIAL);
            h.assertFalse(block.savePlot(),"Oversized snapshot accepted");
            h.assertFalse(block.loadPlot(level),"Oversized reset accepted");
        }
        PersistentPlots.start(level.getServer());
        for (var r : fixture.regions.values()) if ((long)r.sizeX*r.sizeY*r.sizeZ > 1_000_000) {
            h.assertTrue(gson.toJson(r).equals(gson.toJson(PersistentPlots.ledger().regions.get(r.key()))),"Restart altered original geometry/rules/association");
            h.assertTrue(RegionHelper.resolveRule(new Location(level,r.x+r.offsetX,r.y+r.offsetY,r.z+r.offsetZ),null,5)==RegionRuleSet.RuleOverrideType.ALLOW,"Restart lost protection rule");
        }
        var bad = gson.fromJson(gson.toJson(fixture.regions.values().iterator().next()),PlotLedger.Region.class);
        bad.offsetX = Integer.MAX_VALUE;
        bad.x = 1;
        try { PersistentPlots.validateRegion(bad.key(),bad); throw new AssertionError("Malformed geometry accepted"); }
        catch (IllegalStateException expected) { h.assertTrue(expected.getMessage().contains(bad.key()) && expected.getMessage().contains("sizeX") && expected.getMessage().contains("reason="),"Missing diagnostics"); }
        var ledgerPath=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data/cplots/PlotLedger.json");
        String saved=Files.readString(ledgerPath);
        var original=PersistentPlots.ledger().regions.put(bad.key(),bad);
        try { PersistentPlots.save(); throw new AssertionError("Saved a record next startup would reject"); }
        catch (IllegalStateException expected) { h.assertTrue(saved.equals(Files.readString(ledgerPath)),"Invalid save overwrote original ledger"); }
        finally { if(original==null) PersistentPlots.ledger().regions.remove(bad.key()); else PersistentPlots.ledger().regions.put(bad.key(),original); }
        var malformed = new RegionProtectorBlockEntity(PersistentPlots.pos(bad),BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        malformed.setLevel(level); malformed.profile.setOffset(new Location(level,Integer.MAX_VALUE,1,1));
        try { PersistentPlots.captureProtector(malformed); throw new AssertionError("Malformed capture accepted"); }
        catch (IllegalStateException expected) { h.assertTrue(saved.equals(Files.readString(ledgerPath)),"Malformed capture overwrote ledger"); }
        h.assertFalse(PacketAccess.validGeometry(level,new BlockPos(30_000_000,100,0),BlockPos.ZERO,new BlockPos(1,1,1)),"Out of world accepted");
        h.assertFalse(PacketAccess.validGeometry(level,new BlockPos(0,level.getMaxBuildHeight(),0),BlockPos.ZERO,new BlockPos(1,1,1)),"Out of height accepted");
        h.assertFalse(PacketAccess.validRegion(new BlockPos(257,1,1)),"Axis limit removed");
        h.assertTrue(PacketAccess.validOperationRegion(new BlockPos(100,100,100)),"Work cap boundary rejected");
        h.assertFalse(PacketAccess.validOperationRegion(new BlockPos(101,100,100)),"Work cap boundary exceeded");
        h.succeed();
    }
}
