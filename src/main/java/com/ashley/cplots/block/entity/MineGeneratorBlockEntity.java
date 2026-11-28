package com.ashley.cplots.block.entity;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.BlockEntityContainerBase;
import com.ashley.cplots.api.util.helper.NotifyHelper;
import com.ashley.cplots.api.util.helper.MineRegions;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.screen.menu.MineGeneratorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.LinkedHashMap;
import java.util.Map;

public class MineGeneratorBlockEntity extends BlockEntityContainerBase implements net.minecraft.world.WorldlyContainer {
    public static final int MAX_TIME_TO_FILL = 20 * 60 * 4;
    private int remainingTimeToFill = -1;
    private BlockPos regionOffset = BlockPos.ZERO;
    private BlockPos regionSize = new BlockPos(16, 16, 16);
    private boolean outerLayer;
    private int emptyWarningCooldown;
    private CompoundTag invalidGeometry;

    public MineGeneratorBlockEntity(BlockPos pos, BlockState state) { super(BlockEntityRegistry.MINE_GENERATOR.get(), pos, state); }
    @Override public void onLoad() { super.onLoad(); MineRegions.add(this); }
    @Override public void setRemoved() { MineRegions.remove(this); cancelWork(); super.setRemoved(); }
    public void setRegionOffset(Location offset) { cancelWork(); regionOffset = offset.getBlockPos(); markUpdated(); }
    public BlockPos getRegionOffset() { return regionOffset; }
    public void setRegionSize(Location size) { cancelWork(); regionSize = size.getBlockPos(); markUpdated(); }
    public BlockPos getRegionSize() { return regionSize; }
    public boolean hasOuterLayer() { return outerLayer; }
    public void setHasOuterLayer(boolean enabled) { cancelWork(); outerLayer = enabled; markUpdated(); }
    /** Operator repair: preflight every axis before replacing any preserved malformed data. */
    public boolean setGeometry(BlockPos offset, BlockPos size, boolean shell) {
        if (!com.ashley.cplots.packet.PacketAccess.validOperationRegion(size) || !com.ashley.cplots.packet.PacketAccess.validGeometry(level, worldPosition, offset, size)) return false;
        cancelWork();
        regionOffset = offset.immutable();
        regionSize = size.immutable();
        outerLayer = shell;
        invalidGeometry = null;
        markUpdated();
        return true;
    }
    public int getRemainingTimeToFill() { return remainingTimeToFill; }
    public AABB getRegion() {
        BlockPos start = worldPosition.offset(regionOffset);
        return new AABB(Vec3.atLowerCornerOf(start), Vec3.atLowerCornerOf(start.offset(regionSize)));
    }
    public void setRegion(AABB region) {
        BlockPos start = BlockPos.containing(region.minX, region.minY, region.minZ);
        BlockPos end = BlockPos.containing(Math.ceil(region.maxX), Math.ceil(region.maxY), Math.ceil(region.maxZ));
        if (!setGeometry(start.subtract(worldPosition), end.subtract(start), outerLayer))
            throw new IllegalArgumentException("Invalid mine region");
    }
    public AABB getRenderBoundingBox() { return getRegion().inflate(2); }
    private boolean isBoundary(int x, int y, int z) {
        return x == 0 || y == 0 || z == 0 || x == regionSize.getX() - 1 || y == regionSize.getY() - 1 || z == regionSize.getZ() - 1;
    }
    private Map<Block, Integer> palette() {
        Map<Block, Integer> blocks = new LinkedHashMap<>();
        for (int slot = outerLayer ? 1 : 0; slot < getContainerSize(); slot++) {
            ItemStack stack = getItem(slot);
            if (stack.getItem() instanceof BlockItem item && isMineable(item.getBlock()))
                blocks.merge(item.getBlock(), stack.getCount(), Integer::sum);
        }
        return blocks;
    }
    public boolean isInventoryEmpty() { return palette().isEmpty(); }
    /** CPlots control blocks would register nested protectors/mines and could never be cleared again. */
    private static boolean isMineable(Block block) {
        return block != Blocks.AIR && block != BlockRegistry.REGION_PROTECTOR.get()
                && block != BlockRegistry.RENT_ACCEPTOR.get() && block != BlockRegistry.MINE_GENERATOR.get();
    }
    private Block shellBlock() { return getItem(0).getItem() instanceof BlockItem item && isMineable(item.getBlock()) ? item.getBlock() : null; }
    private boolean validLoadedRegion() {
        if (invalidGeometry != null || level == null || !com.ashley.cplots.packet.PacketAccess.validOperationRegion(regionSize)) return false;
        if (!com.ashley.cplots.packet.PacketAccess.validGeometry(level,worldPosition,regionOffset,regionSize)) return false;
        BlockPos start = worldPosition.offset(regionOffset);
        BlockPos end = start.offset(regionSize).offset(-1, -1, -1);
        if (start.getY() < level.getMinBuildHeight() || end.getY() >= level.getMaxBuildHeight()) return false;
        for (int x = start.getX() >> 4; x <= end.getX() >> 4; x++)
            for (int z = start.getZ() >> 4; z <= end.getZ() >> 4; z++)
                if (!level.hasChunk(x, z)) return false;
        return true;
    }
    private static final int IMMEDIATE_WORK_LIMIT = 1024;
    public static final int RETRY_DELAY_TICKS = 100;
    private Work resetWork, fillWork;
    private double lastFillPercentage = 100;
    private long retryAfterTick;

    private final class Work {
        final BlockPos start = worldPosition.offset(regionOffset);
        final int volume = regionSize.getX() * regionSize.getY() * regionSize.getZ();
        final Map<Block, Integer> blocks;
        final int weight;
        final Block shell;
        final boolean announce;
        int cursor, total, filled;
        Work(Map<Block, Integer> blocks, Block shell, boolean announce) {
            this.blocks = blocks;
            this.weight = blocks == null ? 0 : blocks.values().stream().mapToInt(Integer::intValue).sum();
            this.shell = shell;
            this.announce = announce;
        }
    }
    private int resetTicks() { return (int)Math.min(Integer.MAX_VALUE, CPlotsConfig.COMMON.mineResetTime.get() * 20L); }
    private void cancelWork() {
        resetWork = fillWork = null;
        lastFillPercentage = 100;
        retryAfterTick = 0;
    }
    private boolean beginReset(boolean announce) {
        if (resetWork != null) return true;
        if (hasUnresolvedInventory() || level == null || level.isClientSide || !validLoadedRegion()) return false;
        Map<Block, Integer> blocks = palette();
        if (blocks.isEmpty()) return false;
        Block shell = shellBlock();
        if (outerLayer && shell == null) return false;
        resetWork = new Work(blocks, shell, announce);
        retryAfterTick = 0;
        fillWork = null;
        remainingTimeToFill = 0; // An unload/restart repeats the interrupted pass instead of losing the pending reset.
        setChanged();
        return true;
    }
    /** Returns whether regeneration was accepted. Small regions complete immediately; large ones are queued. */
    public boolean resetMine() {
        if (!beginReset(false)) return false;
        if (resetWork.volume <= IMMEDIATE_WORK_LIMIT) processWork(IMMEDIATE_WORK_LIMIT);
        return true;
    }
    /** Large regions return their last completed sample while requesting a bounded fresh scan. */
    public double getFillPercentage() {
        if (resetWork != null) return lastFillPercentage;
        if (fillWork == null && level != null && !level.isClientSide && validLoadedRegion()) fillWork = new Work(null, null, false);
        if (fillWork != null && fillWork.volume <= IMMEDIATE_WORK_LIMIT) processWork(IMMEDIATE_WORK_LIMIT);
        return lastFillPercentage;
    }
    private void checkLowFill() {
        int quickTicks = (int)Math.min(Integer.MAX_VALUE, CPlotsConfig.COMMON.lowFillWarningTime.get() * 20L);
        if (resetWork == null && lastFillPercentage < CPlotsConfig.COMMON.lowFillThreshold.get() && remainingTimeToFill > quickTicks) {
            remainingTimeToFill = quickTicks;
            notifyPlayers("Mine is almost empty! Resetting in " + quickTicks / 20 + " seconds!");
            setChanged();
        }
    }
    /** Called by the shared server scheduler. The returned cell count never exceeds the allowance. */
    public int processWork(int allowance) {
        if (allowance <= 0 || level == null || level.isClientSide || invalidGeometry != null || hasUnresolvedInventory()
                || level.getGameTime() < retryAfterTick) return 0;
        Work work = resetWork != null ? resetWork : fillWork;
        if (work == null) return 0;
        boolean resetting = work == resetWork;
        int used = 0;
        while (used < allowance && work.cursor < work.volume) {
            int index = work.cursor;
            int z = index % regionSize.getZ(), y = index / regionSize.getZ() % regionSize.getY();
            int x = index / (regionSize.getY() * regionSize.getZ());
            BlockPos pos = work.start.offset(x, y, z);
            if (!level.hasChunkAt(pos)) {
                // Pause before any block access. Never load chunks to finish a background job.
                retryAfterTick = level.getGameTime() + 20;
                if (!resetting) fillWork = null;
                break;
            }
            work.cursor++; used++;
            if (pos.equals(worldPosition) || !resetting && outerLayer && isBoundary(x,y,z)) continue;
            BlockState current = level.getBlockState(pos);
            if (!resetting) {
                work.total++;
                if (!current.isAir()) work.filled++;
                continue;
            }
            if (current.is(BlockRegistry.REGION_PROTECTOR.get()) || current.is(BlockRegistry.RENT_ACCEPTOR.get())
                    || current.is(BlockRegistry.MINE_GENERATOR.get())) continue;
            Block selected = work.shell;
            if (!outerLayer || !isBoundary(x,y,z)) {
                int choice = level.random.nextInt(work.weight);
                for (var entry : work.blocks.entrySet()) {
                    choice -= entry.getValue();
                    if (choice < 0) { selected = entry.getKey(); break; }
                }
            }
            level.setBlock(pos, selected.defaultBlockState(), 2);
        }
        if (work.cursor == work.volume) {
            if (resetting) {
                resetWork = null;
                lastFillPercentage = 100;
                remainingTimeToFill = resetTicks();
                markUpdated();
                if (work.announce) notifyPlayers("Mine has been reset.");
            } else {
                fillWork = null;
                lastFillPercentage = work.total == 0 ? 100 : work.filled * 100.0 / work.total;
                checkLowFill();
            }
        }
        return used;
    }
    public static void tick(Level level, BlockPos pos, BlockState state, MineGeneratorBlockEntity mine) {
        if (!level.isClientSide && !mine.isRemoved()) MineRegions.add(mine);
        if (level.isClientSide || mine.invalidGeometry != null || mine.hasUnresolvedInventory()) return;
        if (mine.remainingTimeToFill < 0) mine.remainingTimeToFill = mine.resetTicks();
        if (mine.resetWork != null) return;
        boolean missingShell = mine.outerLayer && mine.shellBlock() == null;
        if (mine.isInventoryEmpty() || missingShell) {
            if (mine.emptyWarningCooldown-- <= 0) {
                mine.notifyPlayers(missingShell && !mine.isInventoryEmpty() ? "Mine outer layer needs a block item in the first slot." : "Mine inventory needs block items.");
                mine.emptyWarningCooldown = RETRY_DELAY_TICKS;
            }
            return;
        }
        if (level.getGameTime() % 20 == 0) {
            if (mine.fillWork == null && level.getGameTime() >= mine.retryAfterTick && mine.validLoadedRegion())
                mine.fillWork = mine.new Work(null, null, false);
            if (mine.remainingTimeToFill > 0 && mine.remainingTimeToFill <= 100)
                mine.notifyPlayers("Mine resetting in " + (mine.remainingTimeToFill + 19) / 20 + " seconds!");
            mine.setChanged();
        }
        if (mine.remainingTimeToFill > 0) mine.remainingTimeToFill--;
        else if (level.getGameTime() >= mine.retryAfterTick && !mine.beginReset(true)) {
            mine.retryAfterTick = level.getGameTime() + RETRY_DELAY_TICKS;
        }
    }
    private void notifyPlayers(String message) { level.getEntitiesOfClass(Player.class, getRegion()).forEach(player -> NotifyHelper.warnChat(player, message)); }
    @Override protected Component getDefaultName() { return Component.translatable("container.mine_generator"); }
    @Override public int getContainerSize() { return 27; }
    // Palette editing belongs to the operator menu. Hoppers (including minecarts) use sided container access.
    @Override public int[] getSlotsForFace(net.minecraft.core.Direction face) { return new int[0]; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, net.minecraft.core.Direction face) { return false; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, net.minecraft.core.Direction face) { return false; }
    @Override public boolean canTakeItem(net.minecraft.world.Container destination, int slot, ItemStack stack) { return false; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return !isInventorySlotUnresolved(slot) && stack.getItem() instanceof BlockItem; }
    @org.jetbrains.annotations.Nullable
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        // Vanilla spectators bypass handleUse and provide no block-position payload.
        if (player.isSpectator()) return null;
        return new MineGeneratorMenu(id, inventory, this);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cancelWork();
        remainingTimeToFill = tag.contains("Time") ? tag.getInt("Time") : -1;
        invalidGeometry = null;
        try {
            String shell = tag.contains("OuterLayer") ? "OuterLayer" : "HasOuterLayer";
            if (tag.contains(shell) && (!tag.contains(shell, net.minecraft.nbt.Tag.TAG_BYTE)
                    || tag.getByte(shell) < 0 || tag.getByte(shell) > 1)) throw new IllegalArgumentException(shell + " must be a boolean byte");
            boolean loadedShell = tag.getBoolean(shell);
            BlockPos loadedOffset = readGeometry(tag, "RegionOffset", "RegionOffset", 0, false);
            // Original RegionEdge already contains dimension counts; never add 1.
            BlockPos loadedSize = readGeometry(tag, "RegionSize", "RegionEdge", 16, true);
            outerLayer = loadedShell; regionOffset = loadedOffset; regionSize = loadedSize;
        } catch (IllegalArgumentException error) {
            invalidGeometry = new CompoundTag();
            for (String key : new String[]{"RegionOffset","RegionEdge","HasOuterLayer","OuterLayer","RegionOffsetX","RegionOffsetY","RegionOffsetZ","RegionSizeX","RegionSizeY","RegionSizeZ"}) {
                if (tag.contains(key)) invalidGeometry.put(key, tag.get(key).copy());
            }
            regionOffset = BlockPos.ZERO; regionSize = BlockPos.ZERO; outerLayer = false;
            com.ashley.cplots.main.CPlots.LOGGER.error("Mine at {} disabled; malformed geometry preserved: {}", worldPosition, error.getMessage());
        }
    }

    private static BlockPos readGeometry(CompoundTag tag, String modern, String legacy, int defaultValue, boolean size) {
        return new BlockPos(readAxis(tag, legacy, modern, "X", defaultValue, size),
                readAxis(tag, legacy, modern, "Y", defaultValue, size), readAxis(tag, legacy, modern, "Z", defaultValue, size));
    }

    private static int readAxis(CompoundTag tag, String legacy, String modern, String axis, int defaultValue, boolean size) {
        // Presence, not nonzero/truthiness, prevents a second conversion when
        // BlockMigrator retains the original compounds alongside canonical fields.
        String key = modern + axis;
        CompoundTag selected = tag;
        if (!tag.contains(key)) {
            if (!tag.contains(legacy)) return defaultValue;
            if (!tag.contains(legacy, net.minecraft.nbt.Tag.TAG_COMPOUND)) throw new IllegalArgumentException(legacy + " must be a compound");
            selected = tag.getCompound(legacy); key = "loc" + axis;
        }
        if (!selected.contains(key, net.minecraft.nbt.Tag.TAG_INT)) throw new IllegalArgumentException(key + " must be an integer");
        int value = selected.getInt(key);
        if (size && value < 0) throw new IllegalArgumentException(key + " must be nonnegative");
        return value;
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Time", remainingTimeToFill);
        if (invalidGeometry != null) {
            invalidGeometry.getAllKeys().forEach(key -> tag.put(key, invalidGeometry.get(key).copy()));
            return;
        }
        tag.putBoolean("OuterLayer", outerLayer);
        tag.putInt("RegionOffsetX", regionOffset.getX()); tag.putInt("RegionOffsetY", regionOffset.getY()); tag.putInt("RegionOffsetZ", regionOffset.getZ());
        tag.putInt("RegionSizeX", regionSize.getX()); tag.putInt("RegionSizeY", regionSize.getY()); tag.putInt("RegionSizeZ", regionSize.getZ());
    }
}

