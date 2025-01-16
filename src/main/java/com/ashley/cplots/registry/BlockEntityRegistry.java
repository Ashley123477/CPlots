package com.ashley.cplots.registry;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.main.CPlotsRef;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Handles setting up the Block Entities for the mod.
 */
public class BlockEntityRegistry {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CPlotsRef.MODID);

    public static final RegistryObject<BlockEntityType<MineGeneratorBlockEntity>> MINE_GENERATOR = BLOCK_ENTITY_TYPES.register(
            "mine_generator",
            () -> BlockEntityType.Builder.of(MineGeneratorBlockEntity::new, BlockRegistry.MINE_GENERATOR.get()).build(null)
    );

    /**
     * Register the BlockEntityTypes with the provided event bus.
     */
    public static void register(IEventBus eventBus) {
        BLOCK_ENTITY_TYPES.register(eventBus);
    }
}
