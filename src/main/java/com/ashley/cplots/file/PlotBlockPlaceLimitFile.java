package com.ashley.cplots.file;

import com.ashley.cplots.api.util.helper.FileHelper;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;

public class PlotBlockPlaceLimitFile {

    public static ArrayList<BlockPlaceLimitEntry> list;

    /**
     * Initializes the block place limit file by reading or creating it with default entries.
     */
    public static void init() {
        list = readCandidate();
    }

    /** Stage and validate the full placement configuration before a reload publishes anything. */
    public static ArrayList<BlockPlaceLimitEntry> readCandidate() {
        ArrayList<BlockPlaceLimitEntry> candidate = FileHelper.readFileOrCreate(
                "PlotBlockPlaceLimit",
                getDefaults(),
                new TypeToken<ArrayList<BlockPlaceLimitEntry>>() {}
        );
        for (BlockPlaceLimitEntry entry : candidate) {
            ResourceLocation id = entry == null || entry.block == null ? null : ResourceLocation.tryParse(entry.block);
            if (id == null || !BuiltInRegistries.BLOCK.containsKey(id) || entry.limit < 0 || entry.blockCountToIncreaseLimit < 0)
                throw new IllegalArgumentException("Invalid block placement limit");
        }
        return candidate;
    }

    /**
     * Provides default entries for the block place limit file.
     *
     * @return A list of default block place limit entries.
     */
    private static ArrayList<BlockPlaceLimitEntry> getDefaults() {
        ArrayList<BlockPlaceLimitEntry> entries = new ArrayList<>();
        entries.add(new BlockPlaceLimitEntry("minecraft:stone", 999, 0));
        return entries;
    }

    /**
     * Retrieves a block place limit entry for the given block.
     *
     * @param block The block to find the limit entry for.
     * @return The block place limit entry if found, otherwise null.
     */
    public static BlockPlaceLimitEntry getEntry(Block block) {
        for (BlockPlaceLimitEntry entry : list) {
            if (entry.getBlock() == block) {
                return entry;
            }
        }
        return null;
    }

    /**
     * Represents an entry in the block place limit file.
     */
    public static final class BlockPlaceLimitEntry {

        private final String block; // Block's registry name
        private final int limit; // Base block placement limit
        private final int blockCountToIncreaseLimit; // Number of blocks required to increase the limit

        /**
         * Constructs a BlockPlaceLimitEntry.
         *
         * @param block The registry name of the block.
         * @param limit The base placement limit for the block.
         * @param blockCountToIncreaseLimit The number of blocks required to increase the limit.
         */
        public BlockPlaceLimitEntry(String block, int limit, int blockCountToIncreaseLimit) {
            this.block = block;
            this.limit = limit;
            this.blockCountToIncreaseLimit = blockCountToIncreaseLimit;
        }

        /**
         * Retrieves the block associated with this entry.
         *
         * @return The block if successfully parsed, otherwise Blocks.AIR.
         */
        public Block getBlock() {
            try {
                ResourceLocation blockId = ResourceLocation.parse(block); // Parse the registry name
                return BuiltInRegistries.BLOCK.getOptional(blockId).orElse(Blocks.AIR); // Safely get the block or default to AIR
            } catch (Exception e) {
                return Blocks.AIR; // Return AIR if any error occurs
            }
        }

        /**
         * Calculates the placement limit for the block based on plot size.
         *
         * @param plotSize The size of the plot.
         * @return The adjusted placement limit.
         */
        public long getLimit(long plotSize) {
            if (plotSize < 0) throw new IllegalArgumentException("Plot volume cannot be negative");
            if (blockCountToIncreaseLimit <= 0) {
                return limit;
            }
            long extra = plotSize / blockCountToIncreaseLimit;
            if (plotSize % blockCountToIncreaseLimit >= (blockCountToIncreaseLimit + 1L) / 2) extra++;
            try { return Math.addExact((long) limit, extra); }
            catch (ArithmeticException overflow) { return Long.MAX_VALUE; }
        }
    }
}
