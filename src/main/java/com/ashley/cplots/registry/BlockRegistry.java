package com.ashley.cplots.registry;

import com.ashley.cplots.block.MineGeneratorBlock;
import com.ashley.cplots.block.RegionProtectorBlock;
import com.ashley.cplots.block.RentAcceptorBlock;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.main.CPlotsRef;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Supplier;

public class BlockRegistry {

    // Create a DeferredRegister for Blocks
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, CPlotsRef.MOD_ID);

    // Create a DeferredRegister for Items (for BlockItems)
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, CPlotsRef.MOD_ID);

    // Register blocks
    public static final DeferredHolder<Block, Block> REGION_PROTECTOR = registerBlockWithItem("region_protector", RegionProtectorBlock::new);
    public static final DeferredHolder<Block, Block> RENT_ACCEPTOR = registerBlockWithItem("rent_acceptor", RentAcceptorBlock::new);
    public static final DeferredHolder<Block, Block> MINE_GENERATOR = registerBlockWithItem("mine_generator", MineGeneratorBlock::new);

    private static <T extends Block> DeferredHolder<Block, T> registerBlockWithItem(String name, Supplier<T> block) {
        DeferredHolder<Block, T> registeredBlock = BLOCKS.register(name, block);
        CPlots.LOGGER.info("Registering BlockItem for: " + name);
        ITEMS.register(name, () -> new BlockItem(registeredBlock.get(), new Item.Properties())); // Specify the creative tab
        return registeredBlock;
    }



    private static <T extends Block> DeferredHolder<Block, T> registerBlockWithCustomItem(String name, Supplier<T> blockSupplier, Supplier<Item> itemSupplier) {
        DeferredHolder<Block, T> block = BLOCKS.register(name, blockSupplier); // Register the block
        ITEMS.register(name, () -> itemSupplier.get()); // Register the custom item
        return block;
    }
}
