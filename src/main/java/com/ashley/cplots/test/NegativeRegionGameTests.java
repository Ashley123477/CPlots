package com.ashley.cplots.test;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.persistence.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cplots_negative") @PrefixGameTestTemplate(false)
public class NegativeRegionGameTests {
    public static final BlockPos TARGET=new BlockPos(-622,101,-612);
    @GameTest(templateNamespace="cplots_negative",template="test_empty",timeoutTicks=200)
    public static void unloadedCrashChunkProtectsAndSaves(GameTestHelper h) {
        check(h,false);
    }
    static void check(GameTestHelper h,boolean restarted) {
        var level=h.getLevel();
        h.assertFalse(level.hasChunkAt(TARGET),"Affected chunk should begin unloaded");
        String key=PersistentPlots.key(level,TARGET);
        if(!restarted) h.assertFalse(PersistentPlots.ledger().regions.containsKey(key),"Expected late capture path from crash");
        else h.assertTrue(PersistentPlots.ledger().regions.containsKey(key),"Restart lost unloaded ledger protection");
        level.getChunk(TARGET);
        h.runAfterDelay(5,()->{
            h.assertTrue(level.getBlockEntity(TARGET) instanceof RegionProtectorBlockEntity,"Native protector missing");
            var block=(RegionProtectorBlockEntity)level.getBlockEntity(TARGET);
            block.onLoad();
            var r=PersistentPlots.ledger().regions.get(key);
            h.assertTrue(r!=null,"Late load not captured");
            h.assertValueEqual(r.priority,10,"Priority changed");
            h.assertValueEqual((int)r.rules[2],1,"Use rule changed");
            for(int x=-628;x<=-620;x++)for(int y=102;y<=105;y++)for(int z=-613;z<=-603;z++) {
                boolean inside=x>=-627&&x< -621&&y==103&&z>=-611&&z< -604;
                h.assertTrue((RegionHelper.resolveRule(new Location(level,x,y,z),null,2)==RegionRuleSet.RuleOverrideType.ALLOW)==inside,"Wrong boundary protection at "+x+","+y+","+z);
            }
            // Priority, global and zero-axis behavior use the same production resolver.
            var global=new RegionProfile(level,new Location(level,0,90,0));global.setGlobal(true);global.setSize(new Location(level,0,0,0));global.setPriority(9);global.getRuleSet().ruleSets[2]=RegionRuleSet.RuleOverrideType.PREVENT;
            var gkey=new RegionHelper.RegionKey(level.dimension(),new BlockPos(0,90,0));RegionHelper.allProfiles.put(gkey,global);
            h.assertTrue(RegionHelper.resolveRule(new Location(level,-627,103,-611),null,2)==RegionRuleSet.RuleOverrideType.ALLOW,"Higher priority local lost");
            h.assertTrue(RegionHelper.resolveRule(new Location(level,-627,103,-604),null,2)==RegionRuleSet.RuleOverrideType.PREVENT,"Global empty geometry lost");
            global.setGlobal(false);
            h.assertTrue(RegionHelper.resolveRule(new Location(level,-627,103,-604),null,2)==RegionRuleSet.RuleOverrideType.OFF,"Zero local must protect no positions");
            global.setGlobal(true);global.setPriority(11);
            h.assertTrue(RegionHelper.resolveRule(new Location(level,-627,103,-611),null,2)==RegionRuleSet.RuleOverrideType.PREVENT,"Higher priority global lost");
            RegionHelper.allProfiles.remove(gkey);
            // Rent snapshot/reset must use the same sorted AABB for signed saves.
            for(int x=-627;x< -621;x++)for(int z=-611;z< -604;z++) {
                level.getChunk(new BlockPos(x,103,z));
                level.setBlockAndUpdate(new BlockPos(x,103,z),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
            block.profile.setType(RegionProfile.Type.COMMERCIAL);
            h.assertTrue(block.savePlot(),"Legacy signed snapshot was rejected or saved wrong dimensions");
            var inside=new BlockPos(-627,103,-611);var outside=new BlockPos(-628,103,-611);
            level.setBlockAndUpdate(inside,net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(outside,net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK.defaultBlockState());
            h.assertTrue(block.loadPlot(level),"Legacy snapshot did not reset");
            h.assertTrue(level.getBlockState(inside).is(net.minecraft.world.level.block.Blocks.STONE),"Reset missed minimum boundary");
            h.assertTrue(level.getBlockState(outside).is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK),"Reset changed outside block");
            block.profile.setType(RegionProfile.Type.NONE);
            PersistentPlots.captureProtector(block);block.setChanged();PersistentPlots.save();level.getServer().saveEverything(false,true,true);
            var nbt=block.saveWithFullMetadata(level.registryAccess());
            if(Boolean.getBoolean("cplots.repairedFixture")) {
                h.assertValueEqual(r.offsetZ,1,"Repair offset lost");
                h.assertValueEqual(r.sizeZ,7,"Repair size lost");
                h.assertTrue(nbt.contains("CPlotsOriginalGeometry"),"Repair evidence lost on load/save/restart");
            }
            if(nbt.contains("CPlotsOriginalGeometry"))h.assertValueEqual(nbt.getCompound("CPlotsOriginalGeometry").getCompound("RegionEdge").getInt("locZ"),-7,"Original evidence lost");
            h.succeed();
        });
    }
}
