package com.ashley.cplots.test;

import com.ashley.cplots.api.util.helper.PlotTemplateSafety;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.*;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@GameTestHolder("cplots_template_safety") @PrefixGameTestTemplate(false)
public final class PlotTemplateSafetyGameTests {
    private static CompoundTag blockSnapshot(String data) throws Exception {
        var snapshot = TagParser.parseTag("{size:[1,1,1],palette:[{Name:'minecraft:chest'}],blocks:[{pos:[0,0,0],state:0}],entities:[]}");
        snapshot.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).put("nbt", TagParser.parseTag(data));
        return snapshot;
    }

    private static CompoundTag entitySnapshot(String data) throws Exception {
        var snapshot = blockSnapshot("{id:'minecraft:chest'}");
        var entity = TagParser.parseTag("{pos:[0.5d,0d,0.5d],blockPos:[0,0,0]}");
        entity.put("nbt", TagParser.parseTag(data));
        snapshot.getList("entities", Tag.TAG_COMPOUND).add(entity);
        return snapshot;
    }

    /** Exercise the commit used by savePlot and the raw-file gate used before a reset. */
    private static void accepted(GameTestHelper h, CompoundTag snapshot) throws Exception {
        var id = ResourceLocation.fromNamespaceAndPath("cplots", "test_safety/" + UUID.randomUUID());
        var file = PlotTemplateSafety.file(h.getLevel(), id);
        var original = snapshot.copy();
        try {
            PlotTemplateSafety.writeSnapshot(h.getLevel(), id, snapshot);
            var bytes = Files.readAllBytes(file);
            h.assertTrue(PlotTemplateSafety.canRead(h.getLevel(), id), "Reset validation rejected valid mod data");
            h.assertValueEqual(snapshot, original, "Save validation modified NBT");
            h.assertValueEqual(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()), original, "Save changed opaque mod data");
            h.assertTrue(Arrays.equals(bytes, Files.readAllBytes(file)), "Reset validation modified the snapshot");
        } finally { Files.deleteIfExists(file); }
    }

    private static void rejected(GameTestHelper h, CompoundTag snapshot, String owner, String path) throws Exception {
        var id = ResourceLocation.fromNamespaceAndPath("cplots", "test_safety/" + UUID.randomUUID());
        var file = PlotTemplateSafety.file(h.getLevel(), id);
        try {
            PlotTemplateSafety.writeSnapshot(h.getLevel(), id, blockSnapshot("{id:'minecraft:chest'}"));
            var previous = Files.readAllBytes(file);
            boolean failed = false;
            try { PlotTemplateSafety.writeSnapshot(h.getLevel(), id, snapshot); }
            catch (IllegalArgumentException error) {
                failed = true;
                h.assertTrue(error.getMessage().contains(owner) && error.getMessage().contains(path),
                        "Missing owner/path in validation error: " + error.getMessage());
            }
            h.assertTrue(failed, "Save accepted invalid inventory data: " + snapshot);
            h.assertTrue(Arrays.equals(previous, Files.readAllBytes(file)), "Rejected save replaced previous snapshot");
            NbtIo.writeCompressed(snapshot, file);
            var invalid = Files.readAllBytes(file);
            h.assertFalse(PlotTemplateSafety.canRead(h.getLevel(), id), "Reset accepted invalid inventory data");
            h.assertTrue(Arrays.equals(invalid, Files.readAllBytes(file)), "Rejected reset changed the snapshot");
        } finally { Files.deleteIfExists(file); }
    }

    @GameTest(templateNamespace="cplots_template_safety", template="test_empty")
    public static void faucetAndOtherOpaqueCountedDataPassSaveAndReset(GameTestHelper h) throws Exception {
        var faucet = TagParser.parseTag("{id:'supplementaries:faucet',fluid:{count:0,id:'moonlight:empty'}}");
        // Supplementaries is optional and absent in this suite. Keep the exact faucet payload in
        // mod data, and use a registered host to exercise the same root-level fluid field too.
        var snapshot = blockSnapshot("{id:'minecraft:chest'}");
        var data = snapshot.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).getCompound("nbt");
        data.put("fluid", faucet.getCompound("fluid").copy());
        data.put("faucetFixture", faucet);
        data.put("nonEmptyFluid", TagParser.parseTag("{count:500,id:'missing_mod:soft_fluid'}"));
        data.put("modStatistics", TagParser.parseTag("{Count:3b,id:'missing_mod:statistic'}"));
        accepted(h, snapshot);
        h.succeed();
    }

    @GameTest(templateNamespace="cplots_template_safety", template="test_empty")
    public static void invalidAndUnconvertedInventoryStillFailsSaveAndReset(GameTestHelper h) throws Exception {
        for (String item : List.of("{id:'missing_mod:valuable',count:1}", "{id:'moonlight:empty',count:0}",
                "{id:'minecraft:diamond',count:0,components:{'missing_mod:component':{}}}", "{id:'minecraft:diamond',Count:0b}",
                "{id:'minecraft:diamond',Count:1b}", "{id:'minecraft:diamond',count:'bad'}",
                "{id:'minecraft:diamond',count:1,components:{'missing_mod:component':{}}}"))
            rejected(h, blockSnapshot("{id:'minecraft:chest',Items:[" + item + "]}"),
                    "block entity minecraft:chest", "blocks[0].nbt.Items[0]");
        rejected(h, blockSnapshot("{id:'minecraft:chest',Items:'broken'}"), "block entity minecraft:chest", "blocks[0].nbt.Items");
        h.succeed();
    }

    @GameTest(templateNamespace="cplots_template_safety", template="test_empty")
    public static void nestedComponentsAndLegacyContainersRemainChecked(GameTestHelper h) throws Exception {
        String bad = "{id:'missing_mod:nested',count:1}";
        for (String component : List.of("minecraft:bundle_contents", "minecraft:charged_projectiles", "minecraft:container")) {
            String contents = component.equals("minecraft:container") ? "{slot:0,item:" + bad + "}" : bad;
            String nestedPath = "blocks[0].nbt.Items[0].components." + component + "[0]"
                    + (component.equals("minecraft:container") ? ".item" : "");
            rejected(h, blockSnapshot("{id:'minecraft:chest',Items:[{id:'minecraft:crossbow',count:1,components:{'"
                    + component + "':[" + contents + "]}}]}"), "block entity minecraft:chest", nestedPath);
        }
        rejected(h, blockSnapshot("{id:'minecraft:chest',Items:[{id:'minecraft:shulker_box',count:1,tag:{BlockEntityTag:{Items:["
                + bad + "]}}}]}"), "block entity minecraft:chest", "blocks[0].nbt.Items[0].tag.BlockEntityTag.Items[0]");
        h.succeed();
    }

    @GameTest(templateNamespace="cplots_template_safety", template="test_empty")
    public static void modHandlersAndNamedStacksKeepTheirItemContext(GameTestHelper h) throws Exception {
        rejected(h, blockSnapshot("{id:'minecraft:chest',handler:{Inventory:[{id:'missing_mod:nested',Count:1b}]}}"),
                "block entity minecraft:chest", "blocks[0].nbt.handler.Inventory[0]");
        rejected(h, blockSnapshot("{id:'minecraft:chest',handler:{slots:[{Slot:2,id:'missing_mod:nested',count:1}]}}"),
                "block entity minecraft:chest", "blocks[0].nbt.handler.slots[0]");
        rejected(h, blockSnapshot("{id:'minecraft:chest',handler:{output:{stack:{id:'missing_mod:nested',count:1}}}}"),
                "block entity minecraft:chest", "blocks[0].nbt.handler.output.stack");
        rejected(h, blockSnapshot("{id:'minecraft:chest',Inventory:{Items:[{id:'missing_mod:nested',count:1}]}}"),
                "block entity minecraft:chest", "blocks[0].nbt.Inventory.Items[0]");
        h.succeed();
    }

    @GameTest(templateNamespace="cplots_template_safety", template="test_empty")
    public static void entitiesEquipmentAndPassengersAreExplicitItemContexts(GameTestHelper h) throws Exception {
        // Deliberately omit Pos: entity context comes from the structure/passenger, not a shape heuristic.
        for (String field : List.of("HandItems", "ArmorItems", "Items", "Item", "ArmorItem", "SaddleItem", "DecorItem", "body_armor_item")) {
            String bad = "{id:'missing_mod:equipment',count:1}";
            boolean list = field.endsWith("Items");
            rejected(h, entitySnapshot("{id:'minecraft:armor_stand'," + field + ":" + (list ? "[" + bad + "]" : bad) + "}"),
                    "entity minecraft:armor_stand", "entities[0].nbt." + field + (list ? "[0]" : ""));
        }
        rejected(h, entitySnapshot("{id:'minecraft:item',Item:{id:'minecraft:diamond',Count:1b}}"),
                "entity minecraft:item", "entities[0].nbt.Item");
        rejected(h, entitySnapshot("{id:'minecraft:pig',Passengers:[{id:'minecraft:armor_stand',HandItems:[{id:'missing_mod:equipment',count:1}]}]}"),
                "entity minecraft:armor_stand", "entities[0].nbt.Passengers[0].HandItems[0]");
        rejected(h, entitySnapshot("{id:'minecraft:armor_stand',HandItems:'broken'}"),
                "entity minecraft:armor_stand", "entities[0].nbt.HandItems");
        accepted(h, entitySnapshot("{id:'minecraft:armor_stand',HandItems:[{},{}],ArmorItems:[{},{},{},{}]}"));
        h.succeed();
    }

    @GameTest(templateNamespace="cplots_template_safety", template="test_empty")
    public static void validNestedItemsAndFluidInsideItemDataPass(GameTestHelper h) throws Exception {
        // Vanilla's codec accepts this registered zero-count stack; it must still decode components.
        accepted(h, blockSnapshot("{id:'minecraft:chest',Items:[{id:'minecraft:diamond',count:0}]}"));
        accepted(h, blockSnapshot("{id:'minecraft:chest',Items:[{id:'minecraft:shulker_box',count:1,components:{"
                + "'minecraft:container':[{slot:0,item:{id:'minecraft:diamond',count:2}}],"
                + "'minecraft:custom_data':{fluid:{id:'moonlight:empty',count:0},metadata:{id:'missing_mod:data',count:7}}}}]}"));
        // Equipment-like names in block data do not establish entity equipment context.
        accepted(h, blockSnapshot("{id:'minecraft:chest',HandItems:{id:'missing_mod:data',count:7}}"));
        accepted(h, blockSnapshot("{id:'minecraft:chest',Inventory:{Items:[]},modData:{item:'identifier',stack:{energy:7}}}"));
        h.succeed();
    }

    @GameTest(templateNamespace="cplots_template_safety", template="test_empty", timeoutTicks=200)
    public static void plotSaveAndResetRoundTripModDataAndRejectInvalidNestedInventory(GameTestHelper h) {
        var level = h.getLevel();
        var control = h.absolutePos(new BlockPos(1, 2, 1));
        var chestPos = control.east(2);
        SnapshotTestChunks.prepare(h, chestPos, new BlockPos(1, 1, 1), () -> {
            level.setBlockAndUpdate(control, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            var protector = (RegionProtectorBlockEntity) level.getBlockEntity(control);
            protector.onLoad();
            protector.profile.setOffset(new Location(level, 2, 0, 0));
            protector.profile.setSize(new Location(level, 1, 1, 1));
            protector.profile.setType(RegionProfile.Type.RESIDENTIAL);
            protector.markUpdated();
            var id = EleventhReviewGameTests.id(protector);
            var file = PlotTemplateSafety.file(level, id);
            try {
                level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
                var chest = (ChestBlockEntity) level.getBlockEntity(chestPos);
                var faucet = TagParser.parseTag("{id:'supplementaries:faucet',fluid:{count:0,id:'moonlight:empty'}}");
                chest.getPersistentData().put("faucet", faucet.copy());
                chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
                h.assertTrue(protector.savePlot(), "Plot save rejected faucet mod data");
                var good = Files.readAllBytes(file);
                chest.setItem(0, ItemStack.EMPTY);
                h.assertTrue(protector.loadPlot(level), "Plot reset rejected faucet mod data");
                chest = (ChestBlockEntity) level.getBlockEntity(chestPos);
                h.assertValueEqual(chest.getPersistentData().getCompound("faucet"), faucet, "Reset lost faucet data");
                h.assertValueEqual(chest.getItem(0).getCount(), 3, "Reset lost real inventory");

                var badItems = TagParser.parseTag("{Items:[{id:'missing_mod:nested',count:1}]}").getList("Items", Tag.TAG_COMPOUND);
                chest.getPersistentData().put("Items", badItems.copy());
                h.assertFalse(protector.savePlot(), "Plot save accepted invalid nested mod inventory");
                h.assertTrue(Arrays.equals(good, Files.readAllBytes(file)), "Rejected plot save replaced snapshot");
                var corrupt = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
                corrupt.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).getCompound("nbt")
                        .getCompound("NeoForgeData").put("Items", badItems.copy());
                NbtIo.writeCompressed(corrupt, file);
                var badBytes = Files.readAllBytes(file);
                h.assertFalse(protector.loadPlot(level), "Plot reset accepted invalid nested mod inventory");
                h.assertTrue(level.getBlockEntity(chestPos) == chest && chest.getItem(0).getCount() == 3,
                        "Rejected plot reset changed the live chest");
                h.assertTrue(Arrays.equals(badBytes, Files.readAllBytes(file)), "Rejected plot reset changed snapshot");
                h.succeed();
            } finally {
                Files.deleteIfExists(file);
                level.getStructureManager().remove(id);
                level.setBlockAndUpdate(chestPos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(control, Blocks.AIR.defaultBlockState());
            }
        });
    }
}
