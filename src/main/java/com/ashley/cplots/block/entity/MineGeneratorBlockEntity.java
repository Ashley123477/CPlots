package com.ashley.cplots.block.entity;

import com.ashley.cplots.api.util.NotifyHelper;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.screen.menu.MineGeneratorMenu;
import com.calemi.ccore.api.blockentity.BaseContainerBlockEntity;
import com.calemi.ccore.api.general.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class MineGeneratorBlockEntity extends BaseContainerBlockEntity {

    public static final int MAX_TIME_TO_FILL = 20 * 60 * 4;
    private int remainingTimeToFill = MAX_TIME_TO_FILL;

    private Location regionOffset = new Location(getLevel(), 0, 0, 0);
    private Location regionSize = new Location(getLevel(), 16, 16, 16);

    private boolean outerLayer = false;

    public MineGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityRegistry.MINE_GENERATOR.get(), pos, state);
    }

    private int emptyInventoryNotificationCooldown = 0; // Cooldown tracker for notifications

    public static void tick(Level level, BlockPos pos, BlockState state, MineGeneratorBlockEntity mineGenerator) {
        int resetTime = CPlotsConfig.COMMON.mineResetTime.get() * 20; // Config reset time in ticks
        int quickResetTime = CPlotsConfig.COMMON.lowFillWarningTime.get() * 20; // Config quick reset time in ticks
        double lowFillThreshold = CPlotsConfig.COMMON.lowFillThreshold.get() / 100.0; // Get the threshold as a fraction

        double currentFillPercentage = Math.round(mineGenerator.getFillPercentage() * 100.0) / 100.0; // Round to 2 decimal places

        // Check if the inventory is empty
        if (mineGenerator.isInventoryEmpty()) {
            if (mineGenerator.emptyInventoryNotificationCooldown <= 0) {
                notifyPlayers(level, pos, "Mine inventory is empty. Unable to operate.");
                mineGenerator.emptyInventoryNotificationCooldown = 100; // 5 seconds in ticks
            } else {
                mineGenerator.emptyInventoryNotificationCooldown--;
            }
            return; // Exit early if inventory is empty
        } else {
            mineGenerator.emptyInventoryNotificationCooldown = 0; // Reset cooldown if inventory is not empty
        }

        if (mineGenerator.remainingTimeToFill > 0) {
            mineGenerator.remainingTimeToFill--;

            // Quick reset logic
            if (currentFillPercentage < lowFillThreshold * 100) { // Use the threshold correctly
                System.out.println("Quick reset condition met: Fill Percentage: " + currentFillPercentage
                        + "% < Threshold: " + (lowFillThreshold * 100) + "%");

                if (mineGenerator.remainingTimeToFill > quickResetTime) {
                    System.out.println("Triggering quick reset. Current Remaining Time: "
                            + (mineGenerator.remainingTimeToFill / 20) + " seconds");
                    mineGenerator.remainingTimeToFill = quickResetTime;
                    notifyPlayers(level, pos, "Mine is almost empty! Resetting in " + quickResetTime / 20 + " seconds!");
                } else {
                    System.out.println("Quick reset skipped. Timer is already less than or equal to quick reset time.");
                }
            } else {
                System.out.println("Quick reset not triggered. Current Fill Percentage: "
                        + currentFillPercentage + "%, Threshold: " + (lowFillThreshold * 100) + "%");
            }
        } else {
            if (!level.isClientSide) {
                mineGenerator.resetMine();
                mineGenerator.remainingTimeToFill = resetTime;
                notifyPlayers(level, pos, "Mine has been reset. Next reset in " + (resetTime / 20) + " seconds!");
            }
        }
    }



    public boolean isInventoryEmpty() {
        for (int i = 0; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) {
                return false; // Found a non-empty slot
            }
        }
        return true; // All slots are empty
    }


    private static void notifyPlayers(Level level, BlockPos pos, String message) {
        if (level.isClientSide()) return;

        AABB region = ((MineGeneratorBlockEntity) level.getBlockEntity(pos)).getRegion();
        level.getEntitiesOfClass(Player.class, region).forEach(player -> {
            NotifyHelper.warnChat(player, message);
        });
    }

    private void resetMine() {
        // Clear the region
        AABB region = getRegion();
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

        // Get the block's own position to skip it
        BlockPos selfPos = this.getBlockPos();

        for (int x = (int) region.minX; x < region.maxX; x++) {
            for (int y = (int) region.minY; y < region.maxY; y++) {
                for (int z = (int) region.minZ; z < region.maxZ; z++) {
                    mutablePos.set(x, y, z);

                    // Skip the block's own position
                    if (mutablePos.equals(selfPos)) {
                        System.out.println("Skipping self position during reset: " + mutablePos);
                        continue;
                    }

                    // Clear the block
                    level.setBlock(mutablePos, Blocks.AIR.defaultBlockState(), 2); // Use flag 2 to minimize neighbor updates
                }
            }
        }

        // Refill the mine
        fillRegion();
    }


    private double getFillPercentage() {
        AABB region = getRegion();

        // Calculate total number of blocks in the region
        int totalBlocks = (int) ((region.maxX - region.minX) * (region.maxY - region.minY) * (region.maxZ - region.minZ)) - 1; // Exclude generator itself
        int filledBlocks = 0;

        // Iterate through the region to count non-air blocks, excluding the generator block
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        BlockPos selfPos = this.getBlockPos();

        for (int x = (int) region.minX; x < region.maxX; x++) {
            for (int y = (int) region.minY; y < region.maxY; y++) {
                for (int z = (int) region.minZ; z < region.maxZ; z++) {
                    mutablePos.set(x, y, z);

                    // Skip the generator block itself
                    if (mutablePos.equals(selfPos)) {
                        continue;
                    }

                    if (!level.getBlockState(mutablePos).isAir()) {
                        filledBlocks++;
                    }
                }
            }
        }

        // Avoid division by zero if totalBlocks is zero
        if (totalBlocks <= 0) {
            return 0.0;
        }

        // Calculate the percentage of filled blocks
        double fillPercentage = (double) filledBlocks / totalBlocks * 100.0;

        System.out.println("Filled Blocks: " + filledBlocks + " / Total Blocks: " + totalBlocks + " => Fill Percentage: " + fillPercentage + "%");

        return fillPercentage;
    }



    public void setRegionOffset(Location offset) {
        this.regionOffset = offset;
    }

    public BlockPos getRegionOffset() {
        return regionOffset.getBlockPos(); // Ensure this returns a valid BlockPos.
    }

    public void setRegionSize(Location size) {
        this.regionSize = size;
    }

    public BlockPos getRegionSize() {
        return regionSize.getBlockPos(); // Ensure this returns a valid BlockPos.
    }

    public AABB getRegion() {
        Vec3 start = new Vec3(getBlockPos().getX() + regionOffset.getX(),
                getBlockPos().getY() + regionOffset.getY(),
                getBlockPos().getZ() + regionOffset.getZ());
        Vec3 end = new Vec3(start.x + regionSize.getX(),
                start.y + regionSize.getY(),
                start.z + regionSize.getZ());
        return new AABB(start, end);
    }

    public void setRegion(AABB aabb) {
        // Convert the doubles to integers
        Vec3i start = new Vec3i((int) aabb.minX, (int) aabb.minY, (int) aabb.minZ);
        Vec3i end = new Vec3i((int) aabb.maxX + 1, (int) aabb.maxY + 1, (int) aabb.maxZ + 1);

        // Subtract the start from the end to calculate size
        end = end.subtract(start);

        // Subtract the block position from the start to calculate offset
        start = start.subtract(new Vec3i(getBlockPos().getX(), getBlockPos().getY(), getBlockPos().getZ()));

        // Update region offset and size
        regionOffset = new Location(level, new BlockPos(start.getX(), start.getY(), start.getZ()));
        regionSize = new Location(level, new BlockPos(end.getX(), end.getY(), end.getZ()));
    }

    public boolean hasOuterLayer() {
        return outerLayer;
    }

    public void setHasOuterLayer(boolean value) {
        outerLayer = value;
    }

    private void fillRegion() {
        Map<Block, Integer> blockCounts = getInventoryBlockCounts();
        if (blockCounts.isEmpty()) {
            System.out.println("Inventory is empty. Skipping fillRegion.");
            return;
        }

        Map<Block, Double> proportions = calculateProportions(blockCounts);
        List<Block> weightedBlocks = createWeightedBlockList(proportions);

        AABB region = getRegion();
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        Random random = new Random();

        BlockPos selfPos = this.getBlockPos();

        System.out.println("Starting fillRegion. Region: " + region + ", SelfPos: " + selfPos);

        for (int x = (int) region.minX; x < region.maxX; x++) {
            for (int y = (int) region.minY; y < region.maxY; y++) {
                for (int z = (int) region.minZ; z < region.maxZ; z++) {
                    mutablePos.set(x, y, z);

                    if (mutablePos.equals(selfPos)) {
                        System.out.println("Skipping self position: " + mutablePos);
                        continue;
                    }

                    Block selectedBlock = weightedBlocks.get(random.nextInt(weightedBlocks.size()));
                    System.out.println("Placing block " + selectedBlock + " at " + mutablePos);
                    level.setBlock(mutablePos, selectedBlock.defaultBlockState(), 3);
                }
            }
        }
    }


    private Map<Block, Integer> getInventoryBlockCounts() {
        Map<Block, Integer> blockCounts = new HashMap<>();

        for (int slot = 0; slot < getContainerSize(); slot++) {
            ItemStack stack = getItem(slot);
            if (!stack.isEmpty()) {
                Block block = Block.byItem(stack.getItem());
                blockCounts.put(block, blockCounts.getOrDefault(block, 0) + stack.getCount());
            }
        }

        return blockCounts;
    }

    private Map<Block, Double> calculateProportions(Map<Block, Integer> blockCounts) {
        Map<Block, Double> proportions = new HashMap<>();
        int totalItems = blockCounts.values().stream().mapToInt(Integer::intValue).sum();

        for (Map.Entry<Block, Integer> entry : blockCounts.entrySet()) {
            proportions.put(entry.getKey(), entry.getValue() / (double) totalItems);
        }

        return proportions;
    }

    private List<Block> createWeightedBlockList(Map<Block, Double> proportions) {
        List<Block> weightedList = new ArrayList<>();

        for (Map.Entry<Block, Double> entry : proportions.entrySet()) {
            int weight = (int) (entry.getValue() * 100); // Scale proportions to weights
            for (int i = 0; i < weight; i++) {
                weightedList.add(entry.getKey());
            }
        }

        return weightedList;
    }

    @Override
    protected MutableComponent getDefaultName() {
        return Component.translatable("container.mine_generator");
    }

    @Override
    public int getContainerSize() {
        return 27;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new MineGeneratorMenu(id, inv, this);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);

        remainingTimeToFill = tag.getInt("Time");

        int offsetX = tag.getInt("RegionOffsetX");
        int offsetY = tag.getInt("RegionOffsetY");
        int offsetZ = tag.getInt("RegionOffsetZ");
        regionOffset = new Location(level, new BlockPos(offsetX, offsetY, offsetZ));

        int sizeX = tag.getInt("RegionSizeX");
        int sizeY = tag.getInt("RegionSizeY");
        int sizeZ = tag.getInt("RegionSizeZ");
        regionSize = new Location(level, new BlockPos(sizeX, sizeY, sizeZ));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);

        tag.putInt("Time", remainingTimeToFill);

        if (regionOffset != null) {
            tag.putInt("RegionOffsetX", regionOffset.getX());
            tag.putInt("RegionOffsetY", regionOffset.getY());
            tag.putInt("RegionOffsetZ", regionOffset.getZ());
        }

        if (regionSize != null) {
            tag.putInt("RegionSizeX", regionSize.getX());
            tag.putInt("RegionSizeY", regionSize.getY());
            tag.putInt("RegionSizeZ", regionSize.getZ());
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        if (regionOffset != null && regionSize != null) {
            BlockPos start = getBlockPos().offset(regionOffset.getBlockPos());
            BlockPos end = start.offset(regionSize.getBlockPos());

            // Inflate slightly to ensure it's not clipped
            return new AABB(start, end).inflate(2.0D);
        }
        return super.getRenderBoundingBox();
    }

}
