package com.ashley.cplots.api.util;

import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class RegionProfile {

    private Level level;

    private int priority;

    private boolean global;
    private Location origin;
    private Location offset;
    private Location size;
    private CompoundTag originalGeometry;

    private RegionRuleSet ruleSet;
    private RentAcceptorBlockEntity rentAcceptor;
    private Type type = Type.NONE;

    public RegionProfile(Level level, Location origin) {
        this.level = level;

        priority = 0;

        global = false;
        this.origin = origin;
        offset = new Location(level, 0, 1, 0);
        size = new Location(level, 1, 1, 1);

        ruleSet = new RegionRuleSet();
        rentAcceptor = null;
    }

    public int getPriority() {
        return priority;
    }

    public Location getOrigin() { return origin; }

    public Level getLevel() { return level; }

    public void bindLevel(Level level) {
        this.level = level;
        origin = new Location(level, origin.getBlockPos());
        offset = new Location(level, offset.getBlockPos());
        size = new Location(level, size.getBlockPos());
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public boolean isGlobal() {
        return global;
    }

    public void setGlobal(boolean global) {
        this.global = global;
    }

    public Location getOffset() {
        return offset;
    }

    public void setOffset(Location offset) {
        this.offset = offset;
    }

    public Location getSize() {
        return size;
    }

    public void setSize(Location size) {
        this.size = size;
    }

    public RegionRuleSet getRuleSet() {
        return ruleSet;
    }

    public RentAcceptorBlockEntity getRentAcceptor() {
        return rentAcceptor;
    }

    public void setRentAcceptor(RentAcceptorBlockEntity rentAcceptor) {
        this.rentAcceptor = rentAcceptor;
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public AABB getRegion() {

        Vec3 start = new Vec3(
                origin.getX() + getOffset().getX(),
                origin.getY() + getOffset().getY(),
                origin.getZ() + getOffset().getZ()
        );

        Vec3 end = new Vec3(
                origin.getX() + getOffset().getX() + getSize().getX(),
                origin.getY() + getOffset().getY() + getSize().getY(),
                origin.getZ() + getOffset().getZ() + getSize().getZ()
        );

        return new AABB(start, end);
    }

    public void setRegion(AABB aabb) {

        // Cast double values to integers for BlockPos
        BlockPos start = new BlockPos(
                (int) Math.floor(aabb.minX),
                (int) Math.floor(aabb.minY),
                (int) Math.floor(aabb.minZ)
        );

        BlockPos end = new BlockPos(
                (int) Math.floor(aabb.maxX),
                (int) Math.floor(aabb.maxY),
                (int) Math.floor(aabb.maxZ)
        ).offset(1, 1, 1); // Adjust for inclusive end coordinates

        // Calculate size and offset
        BlockPos size = end.subtract(start);
        BlockPos offset = start.subtract(new BlockPos(
                origin.getX(),
                origin.getY(),
                origin.getZ()
        ));

        // Set offset and size
        setOffset(new Location(level, offset));
        setSize(new Location(level, size));
    }


    public boolean isInRegion(Entity entity) {
        return entity.level() == level && (global || getRegion().contains(entity.position()));
    }

    public void loadFromNBT(CompoundTag tag) {

        for (String field : new String[]{"RegionOffset", "RegionEdge"}) {
            if (!tag.contains(field, net.minecraft.nbt.Tag.TAG_COMPOUND))
                throw new IllegalStateException("Invalid persisted protector at " + origin + ": missing " + field + "; NBT=" + tag);
            for (String axis : new String[]{"locX", "locY", "locZ"})
                if (!tag.getCompound(field).contains(axis, net.minecraft.nbt.Tag.TAG_INT))
                    throw new IllegalStateException("Invalid persisted protector at " + origin + ": " + field + "." + axis + " must be an integer; NBT=" + tag);
        }

        originalGeometry = tag.contains("CPlotsOriginalGeometry", net.minecraft.nbt.Tag.TAG_COMPOUND)
                ? tag.getCompound("CPlotsOriginalGeometry").copy() : null;

        Location loadedOffset = Location.readFromNBT(level, tag.getCompound("RegionOffset"));
        Location loadedSize = Location.readFromNBT(level, tag.getCompound("RegionEdge"));
        if (loadedOffset != null) offset = loadedOffset;
        if (loadedSize != null) size = loadedSize;

        priority = tag.getInt("Priority");
        global = tag.getBoolean("Global");

        type = Type.fromIndex(tag.getInt("regionType"));

        ruleSet.loadFromNBT(tag);
    }

    public void saveToNBT(CompoundTag tag) {

        if (originalGeometry != null) tag.put("CPlotsOriginalGeometry", originalGeometry.copy());

        CompoundTag regionOffsetTag = new CompoundTag();
        offset.writeToNBT(regionOffsetTag);
        tag.put("RegionOffset", regionOffsetTag);

        CompoundTag regionEdgeTag = new CompoundTag();
        size.writeToNBT(regionEdgeTag);
        tag.put("RegionEdge", regionEdgeTag);

        tag.putInt("Priority", priority);
        tag.putBoolean("Global", global);

        tag.putInt("regionType", type.getIndex());

        ruleSet.saveToNBT(tag);
    }

    public void preserveOriginalGeometry(CompoundTag tag) {
        if (tag.contains("CPlotsOriginalGeometry", net.minecraft.nbt.Tag.TAG_COMPOUND))
            originalGeometry = tag.getCompound("CPlotsOriginalGeometry").copy();
    }

    public enum Type {
        NONE(0, "none"),
        RESIDENTIAL(1, "residential"),
        COMMERCIAL(2, "commercial");

        private final int index;
        private final String name;

        Type(int index, String name) {
            this.index = index;
            this.name = name;
        }

        public int getIndex() {
            return index;
        }

        public String getName() {
            return name;
        }

        public static Type fromIndex(int index) {
            return switch (index) {
                case 1 -> RESIDENTIAL;
                case 2 -> COMMERCIAL;
                default -> NONE;
            };
        }
    }
}
