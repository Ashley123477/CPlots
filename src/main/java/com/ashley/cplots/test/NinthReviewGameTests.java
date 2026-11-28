package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.file.*;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.gametest.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("cplots_ninth_review") @PrefixGameTestTemplate(false)
public final class NinthReviewGameTests {
    private static ResourceLocation id(RegionProtectorBlockEntity block) {
        var dimension = block.getLevel().dimension().location(); var pos = block.getBlockPos();
        return ResourceLocation.fromNamespaceAndPath("cplots", "plots/" + dimension.getNamespace() + "/" + dimension.getPath()
                + "/x" + pos.getX() + "y" + pos.getY() + "z" + pos.getZ());
    }
    private static long loose(ServerLevel level, RegionProfile profile, net.minecraft.world.item.Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, profile.getRegion()).stream().filter(entity -> entity.getItem().is(item))
                .mapToLong(entity -> entity.getItem().getCount()).sum();
    }
    @GameTest(templateNamespace="cplots_ninth_review", template="test_empty")
    public static void repeatedResetsReplaceMobsAndContainersWithoutDeathOrRemovalLoot(GameTestHelper h) throws Exception {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        var protector = (RegionProtectorBlockEntity) level.getBlockEntity(pos); protector.onLoad();
        protector.profile.setType(RegionProfile.Type.RESIDENTIAL); protector.profile.setOffset(new Location(level, 2, 0, 0));
        protector.profile.setSize(new Location(level, 3, 3, 3)); protector.markUpdated();
        Path file = PlotTemplateSafety.file(level, id(protector)); byte[] original = Files.exists(file) ? Files.readAllBytes(file) : null;
        boolean loot = level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT);
        var start = pos.east(2);
        var outside = new Zombie(EntityType.ZOMBIE, level); outside.setPos(start.getX() + 5.5, start.getY(), start.getZ() + .5);
        outside.setNoAi(true); outside.setNoGravity(true); level.addFreshEntity(outside);
        try {
            level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(true, level.getServer());
            for (var cell : BlockPos.betweenClosed(start, start.offset(2, 2, 2))) level.setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
            var mob = new Zombie(EntityType.ZOMBIE, level); mob.setPos(start.getX() + 1.5, start.getY(), start.getZ() + 1.5);
            mob.setNoAi(true); mob.setNoGravity(true); mob.setPersistenceRequired();
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND)); mob.setDropChance(EquipmentSlot.MAINHAND, 2);
            h.assertTrue(level.addFreshEntity(mob), "Could not spawn equipped mob");
            var cart = new MinecartChest(level, start.getX() + .5, start.getY(), start.getZ() + .5);
            cart.setNoGravity(true); cart.setItem(0, new ItemStack(Items.GOLD_INGOT, 7)); level.addFreshEntity(cart);
            var unopened = new MinecartChest(level, start.getX() + 2.5, start.getY(), start.getZ() + .5);
            unopened.setNoGravity(true); unopened.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON); level.addFreshEntity(unopened);
            var savedItem = new ItemEntity(level, start.getX() + .5, start.getY() + 1, start.getZ() + 2.5, new ItemStack(Items.EMERALD, 2));
            savedItem.setNoGravity(true); level.addFreshEntity(savedItem);
            h.assertTrue(protector.savePlot(), "Could not save entity snapshot");
            for (int pass = 0; pass < 3; pass++) {
                var previous = level.getEntities((Entity) null, protector.profile.getRegion(), entity -> true);
                var xp = new ExperienceOrb(level, start.getX() + .5, start.getY(), start.getZ() + .5, 7); level.addFreshEntity(xp);
                h.assertTrue(protector.loadPlot(level), "Entity snapshot failed to load");
                h.assertTrue(previous.stream().allMatch(Entity::isRemoved) && xp.isRemoved(), "Old entities were not immediately removed");
                var mobs = level.getEntitiesOfClass(Zombie.class, protector.profile.getRegion());
                h.assertTrue(mobs.size() == 1 && mobs.getFirst().getMainHandItem().is(Items.DIAMOND), "Equipped snapshot mob was lost or duplicated");
                var carts = level.getEntitiesOfClass(MinecartChest.class, protector.profile.getRegion());
                h.assertValueEqual(carts.size(), 2, "Snapshot container count changed");
                var filled = carts.stream().filter(entity -> entity.getLootTable() == null).findFirst().orElseThrow();
                h.assertTrue(filled.getItem(0).is(Items.GOLD_INGOT) && filled.getItem(0).getCount() == 7, "Restored container inventory changed");
                h.assertTrue(carts.stream().anyMatch(entity -> BuiltInLootTables.SIMPLE_DUNGEON.equals(entity.getLootTable())), "Restored pending loot table was generated or lost");
                h.assertValueEqual(loose(level, protector.profile, Items.DIAMOND), 0L, "Old mob created fresh equipment loot");
                h.assertValueEqual(loose(level, protector.profile, Items.GOLD_INGOT), 0L, "Old container created removal drops");
                h.assertValueEqual(loose(level, protector.profile, Items.EMERALD), 2L, "Saved loose items were lost or duplicated");
                h.assertValueEqual(level.getEntitiesOfClass(ItemEntity.class, protector.profile.getRegion()).size(), 1, "Reset created extra loose loot");
                h.assertTrue(level.getEntitiesOfClass(ExperienceOrb.class, protector.profile.getRegion()).isEmpty(), "Reset left fresh XP");
                h.assertTrue(outside.isAlive() && !outside.isRemoved(), "Reset removed an entity outside the plot");
            }
            // A frame added after saving must be removed with its map marker, without dropping its map.
            var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, start.offset(1, 1, 2), net.minecraft.core.Direction.NORTH);
            var mapItem = MapItem.create(level, start.getX(), start.getZ(), (byte) 0, true, false);
            frame.setItem(mapItem); level.addFreshEntity(frame);
            var map = MapItem.getSavedData(frame.getItem(), level);
            map.tickCarriedBy(h.makeMockPlayer(GameType.SURVIVAL), frame.getItem());
            h.assertValueEqual(map.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()).getList("frames", net.minecraft.nbt.Tag.TAG_COMPOUND).size(), 1, "Map fixture lacks its native frame marker");
            h.assertTrue(protector.loadPlot(level), "Snapshot failed to replace unsaved frame");
            h.assertTrue(frame.isRemoved(), "Reset retained the old item frame");
            h.assertTrue(map.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()).getList("frames", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty(), "Discarded frame left a saved map marker");
            h.assertValueEqual(loose(level, protector.profile, Items.FILLED_MAP), 0L, "Removed frame dropped a fresh map");
            h.succeed();
        } finally {
            level.getEntities((Entity) null, protector.profile.getRegion(), entity -> !(entity instanceof net.minecraft.world.entity.player.Player)).forEach(entity -> {
                if (entity instanceof net.minecraft.world.entity.vehicle.ContainerEntity container) container.setLootTable(null);
                net.minecraft.world.Clearable.tryClear(entity); entity.discard();
            });
            outside.discard(); level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(loot, level.getServer());
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            if (original == null) Files.deleteIfExists(file); else Files.write(file, original); level.getStructureManager().remove(id(protector));
        }
    }
    private static String definitions(String key, String type, long cost) {
        return "{\"" + key + "\":{\"rentType\":\"" + type + "\",\"rentTimeHours\":1,\"rentCost\":" + cost
                + ",\"autoReset\":false,\"resetTimeSeconds\":60}}";
    }
    private static final class Sources implements AutoCloseable {
        final Path local = Path.of(CPlotsRef.CONFIG_DIR).resolve("Plots.json"), cache = local.resolveSibling("Plots.last-valid.json");
        final Map<Path, byte[]> originals = new LinkedHashMap<>();
        final Map<String, Integer> types = RentAcceptorTypesFile.list;
        final boolean remote = CPlotsConfig.COMMON.plotSheetEnabled.get();
        Sources() throws Exception { for (var path : List.of(local, cache)) originals.put(path, Files.exists(path) ? Files.readAllBytes(path) : null); }
        @Override public void close() throws Exception {
            for (var entry : originals.entrySet()) { if (entry.getValue() == null) Files.deleteIfExists(entry.getKey()); else Files.write(entry.getKey(), entry.getValue()); }
            RentAcceptorTypesFile.list = types; CPlotsConfig.COMMON.plotSheetEnabled.set(remote); PlotsFile.init();
            // init may refresh the local-mode cache; restore the exact pre-test bytes too.
            for (var entry : originals.entrySet()) { if (entry.getValue() == null) Files.deleteIfExists(entry.getKey()); else Files.write(entry.getKey(), entry.getValue()); }
        }
    }
    private static RentAcceptorBlockEntity rent(GameTestHelper h, BlockPos relative) {
        var level = h.getLevel(); var pos = h.absolutePos(relative); level.setBlockAndUpdate(pos, BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent = (RentAcceptorBlockEntity) level.getBlockEntity(pos); rent.onLoad(); rent.rentType = "Residential";
        rent.fileKey = "previous_session"; rent.maxRentHours = 8; rent.costToFillRentTime = 321; rent.markUpdated(); return rent;
    }
    @GameTest(templateNamespace="cplots_ninth_review", template="test_empty")
    public static void failedFreshSessionClearsDefinitionsAndPreservesSourcesAndPaidLease(GameTestHelper h) throws Exception {
        try (var sources = new Sources()) {
            var occupied = rent(h, new BlockPos(1, 2, 1)); var vacant = rent(h, new BlockPos(3, 2, 1));
            var actor = h.makeMockPlayer(GameType.SURVIVAL); var team = RegionTeam.create("session_" + UUID.randomUUID(), actor, null);
            occupied.refillRentTime(); occupied.setResidentTeam(team); long expiry = occupied.rentExpirySeconds;
            try {
                for (boolean remote : new boolean[]{false, true}) {
                    CPlotsConfig.COMMON.plotSheetEnabled.set(remote); RentAcceptorTypesFile.list = Map.of("Residential", 3);
                    String valid = definitions("previous_session", "Residential", 777);
                    Files.writeString(sources.local, valid); Files.writeString(sources.cache, valid); PlotsFile.init();
                    h.assertTrue(PlotsFile.list.containsKey("previous_session"), "Previous session baseline did not load");
                    PlotsFile.stop(); RentAcceptorTypesFile.list = Map.of("NewType", 2);
                    byte[] invalid = "{broken}".getBytes(StandardCharsets.UTF_8); Files.write(sources.local, invalid); Files.write(sources.cache, invalid);
                    long revision = PlotsFile.revision; PlotsFile.init();
                    h.assertTrue(PlotsFile.list.isEmpty() && PlotsFile.revision > revision, "New session retained old definitions or revision");
                    h.assertTrue(Arrays.equals(Files.readAllBytes(sources.local), invalid) && Arrays.equals(Files.readAllBytes(sources.cache), invalid), "Failed startup rewrote source/cache");
                    PersistentPlots.loadRent(occupied);
                    h.assertTrue(occupied.residentTeamID.equals(team.getId()) && occupied.rentExpirySeconds == expiry
                            && occupied.maxRentHours == 8 && occupied.costToFillRentTime == 321 && occupied.fileKey.equals("previous_session"), "Failed definition startup changed occupied lease");
                    var before = vacant.saveWithoutMetadata(h.getLevel().registryAccess());
                    String error = RentPayments.pay(actor, vacant);
                    h.assertTrue(error != null && error.contains("retired"), "Vacant missing-key acceptor allowed a new rental");
                    h.assertValueEqual(vacant.saveWithoutMetadata(h.getLevel().registryAccess()), before, "Rejected rental changed vacant acceptor");
                }
            } finally { occupied.emptyRentTime(); team.delete(); }
        } h.succeed();
    }
    @GameTest(templateNamespace="cplots_ninth_review", template="test_empty")
    public static void freshStartupRecoversCurrentValidSourcesAndExplicitReloadFailureRetainsSnapshot(GameTestHelper h) throws Exception {
        try (var sources = new Sources()) {
            RentAcceptorTypesFile.list = Map.of("Residential", 3); CPlotsConfig.COMMON.plotSheetEnabled.set(false);
            Files.writeString(sources.local, "{broken}"); Files.writeString(sources.cache, definitions("cached_current", "Residential", 22));
            PlotsFile.list = Map.of("stale_session", new PlotsFile.PlotEntry("UnknownType", 1, 999, false, 60)); PlotsFile.init();
            h.assertTrue(PlotsFile.list.size() == 1 && PlotsFile.list.containsKey("cached_current"), "Valid cache recovery retained stale session data");
            Files.writeString(sources.local, definitions("local_current", "Residential", 33)); Files.writeString(sources.cache, "{broken}"); PlotsFile.init();
            h.assertTrue(PlotsFile.list.size() == 1 && PlotsFile.list.containsKey("local_current"), "Valid local startup did not replace stale cache/session");
            CPlotsConfig.COMMON.plotSheetEnabled.set(true); Files.writeString(sources.local, "{broken}"); PlotsFile.init();
            h.assertTrue(PlotsFile.list.size() == 1 && PlotsFile.list.containsKey("local_current"), "Remote-mode startup did not recover current valid cache");
            CPlotsConfig.COMMON.plotSheetEnabled.set(false);
            var snapshot = PlotsFile.list; long revision = PlotsFile.revision; byte[] cache = Files.readAllBytes(sources.cache);
            var messages = new ArrayList<String>();
            h.assertFalse(PlotsFile.reloadConfiguration(messages::add), "Invalid explicit reload reported success");
            h.assertTrue(PlotsFile.list == snapshot && PlotsFile.revision == revision && Arrays.equals(Files.readAllBytes(sources.cache), cache), "Failed explicit reload cleared active state/cache");
            h.assertTrue(messages.stream().anyMatch(message -> message.contains("reload failed")), "Failed reload did not report an error");
            Files.writeString(sources.local, definitions("repaired_current", "Residential", 44));
            h.assertTrue(PlotsFile.reloadConfiguration(message -> {}), "Repaired explicit reload failed");
            h.assertTrue(PlotsFile.list.size() == 1 && PlotsFile.list.containsKey("repaired_current"), "Repaired reload did not publish the new snapshot");
        } h.succeed();
    }
}
