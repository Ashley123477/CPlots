package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cplots")
@PrefixGameTestTemplate(false)
public final class PermanentSaveSafetyGameTests {
    private static MineGeneratorBlockEntity mine(GameTestHelper helper,CompoundTag tag) {
        var mine=new MineGeneratorBlockEntity(helper.absolutePos(new BlockPos(1,1,1)),BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        mine.setLevel(helper.getLevel()); mine.loadWithComponents(tag,helper.getLevel().registryAccess()); return mine;
    }
    @GameTest(templateNamespace="cplots",template="test_empty")
    public static void unresolvedAndUnconvertedInventorySurvivesWithoutChangingWeights(GameTestHelper helper)throws Exception {
        CompoundTag tag=TagParser.parseTag("{RegionSizeX:3,RegionSizeY:3,RegionSizeZ:3,OuterLayer:0b,Time:321,Items:[{Slot:0b,id:\"minecraft:stone\",count:11},{Slot:9b,id:\"cplots:unresolved_test_item\",count:37,components:{\"minecraft:custom_data\":{marker:19}}},{Slot:17b,id:\"minecraft:dirt\",Count:23b}]}");
        CompoundTag unknownComponent=TagParser.parseTag("{Slot:21b,id:\"minecraft:stone\",count:7,components:{\"cplots:unresolved_component\":{marker:9}}}");
        tag.getList("Items",10).add(unknownComponent);
        var first=mine(helper,tag);
        helper.assertTrue(first.hasUnresolvedInventory(),"Missing/unconverted item was not retained");
        helper.assertFalse(first.resetMine(),"Partial palette generated different weights");
        helper.assertFalse(first.canPlaceItem(9,new ItemStack(Items.STONE)),"Unresolved slot allowed overwrite");
        MineGeneratorBlockEntity.tick(helper.getLevel(),first.getBlockPos(),first.getBlockState(),first);
        helper.assertValueEqual(first.getRemainingTimeToFill(),321,"Blocked mine countdown changed");
        CompoundTag saved=first.saveWithoutMetadata(helper.getLevel().registryAccess());
        helper.assertValueEqual(saved.getList("Items",10),tag.getList("Items",10),"Unknown ID/components or unconverted Count/Slot changed");
        var reloaded=mine(helper,saved);
        helper.assertValueEqual(reloaded.getItem(0).getCount(),11,"Resolved weight changed");
        helper.assertTrue(reloaded.hasUnresolvedInventory(),"Reload dropped opaque inventory");
        helper.assertValueEqual(reloaded.saveWithoutMetadata(helper.getLevel().registryAccess()).getList("Items",10),tag.getList("Items",10),"Second save discarded unresolved inventory");
        helper.succeed();
    }
    @GameTest(templateNamespace="cplots",template="test_empty")
    public static void malformedSelectedGeometryDisablesRefillAndSurvivesSave(GameTestHelper helper)throws Exception {
        for(String input:new String[]{"{RegionOffset:{locX:1,locY:\"bad\",locZ:2}}","{RegionSizeX:-1}","{OuterLayer:2b}","{RegionSizeX:\"bad\",RegionEdge:{locX:9,locY:8,locZ:7}}"}) {
            CompoundTag tag=TagParser.parseTag(input); tag.putInt("Time",731); var first=mine(helper,tag);
            helper.assertFalse(first.resetMine(),"Malformed geometry generated guessed bounds");
            MineGeneratorBlockEntity.tick(helper.getLevel(),first.getBlockPos(),first.getBlockState(),first);
            helper.assertValueEqual(first.getRemainingTimeToFill(),731,"Malformed geometry changed countdown");
            CompoundTag saved=first.saveWithoutMetadata(helper.getLevel().registryAccess());
            for(String key:tag.getAllKeys()) helper.assertValueEqual(saved.get(key),tag.get(key),"Malformed field evidence lost: "+key);
            helper.assertFalse(mine(helper,saved).resetMine(),"Reload guessed malformed geometry");
        }
        var authoritative=mine(helper,TagParser.parseTag("{RegionOffsetX:0,RegionOffsetY:-3,RegionOffsetZ:0,RegionSizeX:5,RegionSizeY:3,RegionSizeZ:7,OuterLayer:0b,RegionOffset:\"obsolete\",RegionEdge:{locX:\"obsolete\"},HasOuterLayer:2b}"));
        helper.assertValueEqual(authoritative.getRegionSize(),new BlockPos(5,3,7),"Obsolete invalid legacy value overrode valid modern geometry");
        helper.assertFalse(authoritative.hasOuterLayer(),"Obsolete malformed shell overrode modern false");
        helper.assertFalse(authoritative.saveWithoutMetadata(helper.getLevel().registryAccess()).contains("RegionEdge"),"Valid canonical save retained obsolete malformed geometry"); helper.succeed();
    }
}
