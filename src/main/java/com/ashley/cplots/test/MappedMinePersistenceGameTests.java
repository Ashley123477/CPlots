package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.nio.file.*;
import java.io.DataInputStream;

@GameTestHolder("cplots_migration")
@PrefixGameTestTemplate(false)
public final class MappedMinePersistenceGameTests {
    @GameTest(templateNamespace="cplots_migration",template="test_empty")
    public static void fullyMappedFixturesRoundTripWithoutBlockMigrator(GameTestHelper helper)throws Exception {
        helper.assertFalse(net.neoforged.fml.ModList.get().isLoaded("blockmigrator"),"Fixture validation still depends on BlockMigrator");
        for(String name:new String[]{"shell","negative-offset"}) {
            CompoundTag tag;
            try(var input=new DataInputStream(Files.newInputStream(Path.of("../porting/legacy-fixtures/mapped/"+name+"-runtime-after.nbt")))){tag=NbtIo.read(input);}
            var expected=tag.getList("Items",10).copy();
            helper.assertValueEqual(expected.size(),name.equals("shell")?18:2,"Mapped fixture item census changed");
            for(Tag raw:expected) helper.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(((CompoundTag)raw).getString("id"))),"Target registry missing mapped fixture item");
            var pos=new BlockPos(tag.getInt("x"),tag.getInt("y"),tag.getInt("z"));
            var mine=new MineGeneratorBlockEntity(pos,BlockRegistry.MINE_GENERATOR.get().defaultBlockState()); mine.setLevel(helper.getLevel()); mine.loadWithComponents(tag,helper.getLevel().registryAccess());
            helper.assertFalse(mine.hasUnresolvedInventory(),"Mapped fixture has unresolved inventory");
            var bounds=mine.getRegion(); boolean shell=mine.hasOuterLayer(); int countdown=mine.getRemainingTimeToFill();
            for(int cycle=0;cycle<3;cycle++) {
                CompoundTag saved=mine.saveWithFullMetadata(helper.getLevel().registryAccess());
                helper.assertValueEqual(saved.getList("Items",10),expected,"Canonical save changed mapped inventory slots/counts/components");
                helper.assertFalse(saved.contains("RegionOffset")||saved.contains("RegionEdge")||saved.contains("HasOuterLayer"),"Canonical save retained obsolete geometry");
                var next=new MineGeneratorBlockEntity(pos,mine.getBlockState());next.setLevel(helper.getLevel());next.loadWithComponents(saved,helper.getLevel().registryAccess());
                helper.assertValueEqual(next.getRegion(),bounds,"Mine geometry changed on reload");helper.assertValueEqual(next.hasOuterLayer(),shell,"Mine shell changed on reload");helper.assertValueEqual(next.getRemainingTimeToFill(),countdown,"Mine countdown changed on reload");
                helper.assertFalse(next.hasUnresolvedInventory(),"Canonical reload lost item registrations");mine=next;
                var checkpoint=Path.of("../porting/restart-checkpoint");Files.createDirectories(checkpoint);try(var out=new java.io.DataOutputStream(Files.newOutputStream(checkpoint.resolve(name+"-mine.nbt")))){NbtIo.write(saved,out);}
            }
        }
        helper.succeed();
    }
}
