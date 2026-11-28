package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("cplots_eleventh_review") @PrefixGameTestTemplate(false)
public final class EleventhReviewGameTests {
    static final BlockPos CHECKPOINT = new BlockPos(23000, 100, 23000);
    interface Scenario { void run() throws Exception; }
    private static void trackCheckpoint(GameTestHelper h) throws Exception {
        var field = ServerLevel.class.getDeclaredField("entityManager"); field.setAccessible(true);
        var manager = (net.minecraft.world.level.entity.PersistentEntitySectionManager<?>) field.get(h.getLevel());
        manager.updateChunkStatus(new net.minecraft.world.level.ChunkPos(CHECKPOINT), net.minecraft.world.level.entity.Visibility.TICKING);
    }
    static void atCheckpoint(GameTestHelper h, Scenario scenario) throws Exception {
        h.getLevel().getChunkAt(CHECKPOINT);
        h.getLevel().setChunkForced(CHECKPOINT.getX() >> 4, CHECKPOINT.getZ() >> 4, true);
        trackCheckpoint(h);
        // Entity section visibility follows chunk tracking asynchronously, unlike block access.
        h.runAfterDelay(20, () -> {
            try { trackCheckpoint(h); scenario.run(); } catch (Exception error) { h.fail(error.toString()); }
        });
    }
    static ResourceLocation id(RegionProtectorBlockEntity block) {
        var dim = block.getLevel().dimension().location(); var pos = block.getBlockPos();
        return ResourceLocation.fromNamespaceAndPath("cplots", "plots/" + dim.getNamespace() + "/" + dim.getPath()
                + "/x" + pos.getX() + "y" + pos.getY() + "z" + pos.getZ());
    }
    static final class Fixture implements AutoCloseable {
        final ServerLevel level; final RegionProtectorBlockEntity block; final BlockPos start; final Path file;
        Fixture(ServerLevel level, BlockPos pos) throws Exception {
            this.level = level;
            for (int x = pos.getX() >> 4; x <= (pos.getX() + 7) >> 4; x++)
                for (int z = (pos.getZ() - 1) >> 4; z <= (pos.getZ() + 5) >> 4; z++) level.getChunk(x, z);
            level.setBlockAndUpdate(pos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            block = (RegionProtectorBlockEntity) level.getBlockEntity(pos); block.onLoad();
            block.profile.setType(RegionProfile.Type.RESIDENTIAL); block.profile.setOffset(new Location(level, 2, 0, 0));
            block.profile.setSize(new Location(level, 6, 6, 6)); block.markUpdated(); start = pos.east(2);
            file = PlotTemplateSafety.file(level, id(block));
            PlotSnapshotEntities.discard(level, entities());
            for (var cell : BlockPos.betweenClosed(start, start.offset(5, 5, 5))) level.setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
        }
        List<Entity> entities() { return level.getEntities((Entity) null, block.profile.getRegion(), entity -> !(entity instanceof net.minecraft.world.entity.player.Player)); }
        <T extends Entity> T add(T entity, double x, double z) {
            entity.setPos(start.getX() + x, start.getY() + 1, start.getZ() + z); entity.setNoGravity(true);
            if (entity instanceof Mob mob) { mob.setNoAi(true); mob.setPersistenceRequired(); }
            if (!level.addFreshEntity(entity)) throw new IllegalStateException("Fixture entity could not spawn"); return entity;
        }
        @Override public void close() throws Exception {
            PlotSnapshotEntities.discard(level, entities());
            level.setBlockAndUpdate(block.getBlockPos(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(block.getBlockPos().north(), Blocks.AIR.defaultBlockState());
            Files.deleteIfExists(file); level.getStructureManager().remove(id(block));
        }
    }
    static Set<UUID> assertForest(GameTestHelper h, RegionProtectorBlockEntity block) {
        var level = h.getLevel(); var bounds = block.profile.getRegion();
        var boats = level.getEntitiesOfClass(Boat.class, bounds);
        h.assertTrue(boats.size() == 1 && boats.getFirst().getPassengers().size() == 1 && boats.getFirst().getFirstPassenger() instanceof Pig,
                "Boat/pig relationship was lost or duplicated");
        var pig = boats.getFirst().getFirstPassenger();
        h.assertTrue(pig.getPassengers().size() == 1 && pig.getFirstPassenger() instanceof Chicken, "Nested chicken relationship was lost");
        var carts = level.getEntitiesOfClass(MinecartChest.class, bounds);
        h.assertTrue(carts.size() == 1 && carts.getFirst().getItem(0).is(Items.GOLD_INGOT) && carts.getFirst().getItem(0).getCount() == 7, "Vehicle inventory changed");
        h.assertTrue(carts.getFirst().getFirstPassenger() instanceof Zombie zombie && zombie.getMainHandItem().is(Items.DIAMOND), "Equipped vehicle passenger was lost");
        var all = level.getEntities((Entity) null, bounds, entity -> true);
        h.assertValueEqual(all.size(), 5, "Snapshot entities/loot were lost or duplicated");
        Set<UUID> ids = new HashSet<>(); all.forEach(entity -> ids.add(entity.getUUID()));
        h.assertValueEqual(ids.size(), 5, "Replacement UUIDs are not unique"); return ids;
    }
    @GameTest(templateNamespace="cplots_eleventh_review", template="test_empty")
    public static void mountedForestsRoundTripRepeatedlyAndPersistForRestart(GameTestHelper h) throws Exception {
        atCheckpoint(h, () -> {
        // Far-away native checkpoint deliberately survives for a second JVM.
        var f = new Fixture(h.getLevel(), CHECKPOINT);
        var boat = f.add(EntityType.BOAT.create(f.level), 2.5, 2.5);
        var pig = f.add(EntityType.PIG.create(f.level), 2.5, 2.5);
        var chicken = f.add(EntityType.CHICKEN.create(f.level), 2.5, 2.5);
        h.assertTrue(pig.startRiding(boat, true) && chicken.startRiding(pig, true), "Could not build nested fixture");
        boat.positionRider(pig); pig.positionRider(chicken);
        var cart = f.add(new MinecartChest(f.level, 0, 0, 0), .5, .5); cart.setItem(0, new ItemStack(Items.GOLD_INGOT, 7));
        var zombie = f.add(new Zombie(EntityType.ZOMBIE, f.level), .5, .5);
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND)); zombie.setDropChance(EquipmentSlot.MAINHAND, 2);
        h.assertTrue(zombie.startRiding(cart, true), "Could not mount equipped passenger"); cart.positionRider(zombie);
        h.assertValueEqual(f.entities().size(), 5, "Checkpoint entity sections are not queryable");
        boolean saved = f.block.savePlot();
        var failure = RegionProtectorBlockEntity.class.getDeclaredField("plotFailure"); failure.setAccessible(true);
        h.assertTrue(saved, "Mounted snapshot could not be saved: " + failure.get(f.block));
        h.assertTrue(PlotTemplateSafety.canRead(f.level, id(f.block)), "Mounted snapshot could not be read");
        var tag = NbtIo.readCompressed(f.file, NbtAccounter.unlimitedHeap());
        h.assertValueEqual(tag.getList("entities", Tag.TAG_COMPOUND).size(), 2, "Passengers were duplicated as top-level records");
        Set<UUID> prior = assertForest(h, f.block);
        for (int pass = 0; pass < 3; pass++) {
            var old = f.entities();
            h.assertTrue(f.block.loadPlot(f.level), "Mounted snapshot did not load");
            h.assertTrue(old.stream().allMatch(Entity::isRemoved), "Old forest survived reset");
            var current = assertForest(h, f.block);
            h.assertTrue(Collections.disjoint(prior, current), "Reset reused root/passenger UUIDs"); prior = current;
        }
        h.succeed();
        });
    }
    @GameTest(templateNamespace="cplots_eleventh_review", template="test_empty")
    public static void rejectedCaptureKeepsSnapshotBytesCachedTemplateAndSaveTime(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1)))) {
            f.level.setBlockAndUpdate(f.start, Blocks.STONE.defaultBlockState());
            h.assertTrue(f.block.savePlot(), "Could not create good baseline");
            byte[] bytes = Files.readAllBytes(f.file); long savedAt = f.block.lastSaveTime;
            var cached = f.level.getStructureManager().get(id(f.block)).orElseThrow();
            f.level.setBlockAndUpdate(f.start.east(), BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
            var mine = (MineGeneratorBlockEntity) f.level.getBlockEntity(f.start.east());
            var invalid = mine.saveWithoutMetadata(f.level.registryAccess()); var items = new ListTag(); var unknown = new CompoundTag();
            unknown.putByte("Slot", (byte) 0); unknown.putString("id", "missing_mod:block"); unknown.putInt("count", 1); items.add(unknown); invalid.put("Items", items);
            mine.loadWithComponents(invalid, f.level.registryAccess());
            h.assertTrue(mine.hasUnresolvedInventory(), "Invalid item fixture did not retain native data");
            h.assertFalse(f.block.savePlot(), "Invalid capture reported success");
            h.assertTrue(Arrays.equals(bytes, Files.readAllBytes(f.file)), "Rejected capture replaced good snapshot bytes");
            h.assertValueEqual(f.block.lastSaveTime, savedAt, "Rejected capture advanced save time");
            h.assertTrue(f.level.getStructureManager().get(id(f.block)).orElseThrow() == cached, "Rejected capture replaced cached template");
            f.level.setBlockAndUpdate(f.start.east(), Blocks.AIR.defaultBlockState());
            // A riding group crossing the bounds must also fail without corrupting the prior snapshot.
            var boat = f.add(EntityType.BOAT.create(f.level), 1.5, 1.5);
            var chicken = f.add(EntityType.CHICKEN.create(f.level), 1.5, 1.5); chicken.startRiding(boat, true);
            chicken.setPos(f.start.getX() + 8, f.start.getY(), f.start.getZ());
            h.assertFalse(f.block.savePlot(), "Out-of-bounds passenger was saved");
            h.assertTrue(Arrays.equals(bytes, Files.readAllBytes(f.file)) && f.block.lastSaveTime == savedAt, "Boundary rejection changed saved snapshot");
            chicken.discard(); boat.discard();
            f.level.setBlockAndUpdate(f.start, Blocks.DIRT.defaultBlockState());
            h.assertTrue(f.block.loadPlot(f.level) && f.level.getBlockState(f.start).is(Blocks.STONE), "Good prior snapshot was no longer usable");
        } h.succeed();
    }
    public static final class RejectChicken {
        final ServerLevel level; final UUID original;
        RejectChicken(ServerLevel level, UUID original) { this.level = level; this.original = original; }
        @SubscribeEvent public void join(EntityJoinLevelEvent event) {
            if (event.getLevel() == level && event.getEntity() instanceof Chicken && !event.getEntity().getUUID().equals(original)) event.setCanceled(true);
        }
    }
    @GameTest(templateNamespace="cplots_eleventh_review", template="test_empty")
    public static void legacyPassengerNbtRestoresAndSpawnRejectionRetainsOriginalsAndTenant(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1)))) {
            var rentPos = f.block.getBlockPos().north(); f.level.setBlockAndUpdate(rentPos, BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
            var rent = (RentAcceptorBlockEntity) f.level.getBlockEntity(rentPos); rent.onLoad(); f.block.checkForRentAcceptors();
            var team = RegionTeam.create("passenger_" + UUID.randomUUID(), h.makeMockPlayer(GameType.SURVIVAL), null);
            try {
                rent.rentType = "Residential"; rent.refillRentTime(); rent.setResidentTeam(team);
                var tenancy = PersistentPlots.tenant(f.block.profile).tenancyId;
                var boat = f.add(EntityType.BOAT.create(f.level), 2.5, 2.5);
                var chicken = f.add(EntityType.CHICKEN.create(f.level), 2.5, 2.5);
                h.assertTrue(chicken.startRiding(boat, true), "Could not mount legacy fixture"); boat.positionRider(chicken);
                var legacy = new StructureTemplate(); legacy.fillFromWorld(f.level, f.start, new BlockPos(6, 6, 6), true, Blocks.STRUCTURE_VOID);
                var tag = legacy.save(new CompoundTag());
                tag.getList("entities", Tag.TAG_COMPOUND).removeIf(raw -> ((CompoundTag) raw).getCompound("nbt").getString("id").isEmpty());
                Files.createDirectories(f.file.getParent()); NbtIo.writeCompressed(tag, f.file);
                h.assertTrue(PlotTemplateSafety.canRead(f.level, id(f.block)), "Native legacy passenger data is not valid");
                var blocker = new RejectChicken(f.level, chicken.getUUID()); NeoForge.EVENT_BUS.register(blocker);
                try {
                    h.assertFalse(f.block.loadPlotAutomatically(f.level), "Rejected passenger spawn reported success");
                    h.assertTrue(boat.isAlive() && chicken.isAlive() && chicken.getVehicle() == boat, "Rejected spawn removed/dismounted originals");
                    h.assertValueEqual(f.entities().size(), 2, "Rejected spawn left partial replacement entities or loot");
                    h.assertTrue(team.getId().equals(rent.residentTeamID) && tenancy.equals(PersistentPlots.tenant(f.block.profile).tenancyId), "Rejected spawn ended tenancy");
                } finally { NeoForge.EVENT_BUS.unregister(blocker); }
                // Advance only the retry gate; the saved snapshot/settings/revision stay unchanged.
                var retry = RegionProtectorBlockEntity.class.getDeclaredField("nextAutomaticResetCheck"); retry.setAccessible(true); retry.setLong(f.block, 0);
                h.assertTrue(f.block.loadPlotAutomatically(f.level), "Transient spawn failure stayed suspended after its hook was removed");
                h.assertTrue(boat.isRemoved() && chicken.isRemoved(), "Successful load kept originals");
                var boats = f.level.getEntitiesOfClass(Boat.class, f.block.profile.getRegion());
                h.assertTrue(boats.size() == 1 && boats.getFirst().getFirstPassenger() instanceof Chicken, "Legacy passenger was silently lost");
            } finally { team.delete(); }
        } h.succeed();
    }
}
