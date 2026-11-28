package com.ashley.cplots.api.util.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.phys.*;
import java.util.*;

/** Native structure entity records with each riding tree captured and restored exactly once. */
public final class PlotSnapshotEntities {
    private PlotSnapshotEntities() { }

    public static ListTag capture(ServerLevel level, AABB bounds, BlockPos origin) {
        Set<Entity> included = new LinkedHashSet<>(level.getEntities((Entity) null, bounds,
                entity -> !(entity instanceof Player) && bounds.contains(entity.position())));
        var records = new ListTag();
        for (Entity entity : included) {
            if (included.contains(entity.getVehicle())) continue;
            if (entity.isPassenger()) throw new IllegalArgumentException("An entity rides a vehicle outside the snapshot. Move the entire riding group inside first.");
            CompoundTag data = captureTree(entity, included);
            Vec3 relative = entity.position().subtract(Vec3.atLowerCornerOf(origin));
            BlockPos block = entity instanceof Painting painting ? painting.getPos().subtract(origin) : BlockPos.containing(relative);
            var record = new CompoundTag(); record.put("nbt", data); record.put("pos", vector(relative));
            var blockPos = new ListTag();
            for (int value : new int[]{block.getX(), block.getY(), block.getZ()}) blockPos.add(IntTag.valueOf(value));
            record.put("blockPos", blockPos); records.add(record);
        }
        return records;
    }
    private static CompoundTag captureTree(Entity entity, Set<Entity> included) {
        var data = new CompoundTag();
        if (!entity.saveAsPassenger(data)) throw new IllegalArgumentException("Entity cannot be saved: " + EntityType.getKey(entity.getType()));
        data.remove("Passengers");
        var passengers = new ListTag();
        for (Entity passenger : entity.getPassengers()) {
            if (passenger instanceof Player) continue;
            if (!included.contains(passenger)) throw new IllegalArgumentException("A passenger is outside the snapshot. Move the entire riding group inside first.");
            passengers.add(captureTree(passenger, included));
        }
        if (!passengers.isEmpty()) data.put("Passengers", passengers);
        return data;
    }
    /** Decode every root/passenger before cleanup. Native structure placement ignores Passengers NBT. */
    public static List<Entity> prepare(CompoundTag snapshot, ServerLevel level, BlockPos origin, AABB bounds) {
        var roots = new ArrayList<Entity>();
        for (Tag raw : snapshot.getList("entities", Tag.TAG_COMPOUND)) {
            var record = (CompoundTag) raw;
            var pos = record.getList("pos", Tag.TAG_DOUBLE);
            if (pos.size() != 3) throw new IllegalArgumentException("Snapshot entity position must have three coordinates");
            Vec3 target = new Vec3(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2)).add(Vec3.atLowerCornerOf(origin));
            if (!bounds.contains(target)) throw new IllegalArgumentException("Snapshot entity is outside the plot");
            var data = record.getCompound("nbt").copy();
            var old = data.getList("Pos", Tag.TAG_DOUBLE);
            Vec3 shift = target.subtract(new Vec3(old.getDouble(0), old.getDouble(1), old.getDouble(2)));
            int expected = count(data);
            Entity root = EntityType.loadEntityRecursive(data, level, entity -> {
                // Never reuse saved UUIDs, including passengers while the originals are still alive.
                entity.setUUID(UUID.randomUUID());
                if (entity instanceof BlockAttachedEntity attached) {
                    // Paintings' rendered centers differ from their attachment cells, especially even sizes.
                    // setPos/moveTo interprets its coordinates as the attachment cell, not that center.
                    Vec3 moved = Vec3.atLowerCornerOf(attached.getPos()).add(shift);
                    attached.setPos(moved.x, moved.y, moved.z);
                } else {
                    Vec3 moved = entity.position().add(shift);
                    entity.moveTo(moved.x, moved.y, moved.z, entity.getYRot(), entity.getXRot());
                }
                return entity;
            });
            if (root == null || root.getSelfAndPassengers().count() != expected)
                throw new IllegalArgumentException("Could not restore every saved entity/passenger");
            root.getSelfAndPassengers().forEach(vehicle -> vehicle.getPassengers().forEach(vehicle::positionRider));
            if (root.getSelfAndPassengers().anyMatch(entity -> !bounds.contains(entity.position())))
                throw new IllegalArgumentException("Restored passenger is outside the plot");
            roots.add(root);
        }
        return roots;
    }
    private static int count(CompoundTag data) {
        int count = 1;
        for (Tag child : data.getList("Passengers", Tag.TAG_COMPOUND)) count += count((CompoundTag) child);
        return count;
    }
    private static ListTag vector(Vec3 value) {
        var result = new ListTag();
        result.add(DoubleTag.valueOf(value.x)); result.add(DoubleTag.valueOf(value.y)); result.add(DoubleTag.valueOf(value.z));
        return result;
    }
    /** Spawn hooks can reject any member. Callers retain originals unless the whole forest was accepted. */
    public static boolean spawn(ServerLevel level, List<Entity> roots) {
        var all = roots.stream().flatMap(Entity::getSelfAndPassengers).toList();
        try {
            for (Entity entity : all) if (!level.addFreshEntity(entity)) { discard(level, all, false); return false; }
            return true;
        } catch (RuntimeException error) {
            discard(level,all,false);
            throw error;
        }
    }
    public static void discard(ServerLevel level, Collection<? extends Entity> entities) {
        discard(level, entities, true);
    }
    /** Failed/unspawned replacements must not remove original map markers at the same position. */
    public static void discardReplacements(ServerLevel level, Collection<? extends Entity> entities) {
        discard(level, entities, false);
    }
    private static void discard(ServerLevel level, Collection<? extends Entity> entities, boolean removeMapMarkers) {
        for (Entity entity : entities) {
            if (entity instanceof ItemFrame frame) {
                // A rolled-back replacement must not remove the original frame's marker at the same position.
                var map = removeMapMarkers ? MapItem.getSavedData(frame.getItem(), level) : null;
                if (map != null) { map.removedFromFrame(frame.getPos(), frame.getId()); map.setDirty(true); }
                frame.getItem().setEntityRepresentation(null);
            }
            if (entity instanceof ContainerEntity container) container.setLootTable(null);
            Clearable.tryClear(entity);
            entity.discard();
        }
    }
}
