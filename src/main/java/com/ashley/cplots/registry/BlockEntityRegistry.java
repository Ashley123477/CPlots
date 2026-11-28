package com.ashley.cplots.registry;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.main.CPlotsRef;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Handles setting up the Block Entities for the mod.
 */
public class BlockEntityRegistry {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, CPlotsRef.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MineGeneratorBlockEntity>> MINE_GENERATOR = BLOCK_ENTITY_TYPES.register(
            "mine_generator",
            () -> BlockEntityType.Builder.of(MineGeneratorBlockEntity::new, BlockRegistry.MINE_GENERATOR.get()).build(null)
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RegionProtectorBlockEntity>> REGION_PROTECTOR = BLOCK_ENTITY_TYPES.register(
            "region_protector",
            () -> BlockEntityType.Builder.of(RegionProtectorBlockEntity::new, BlockRegistry.REGION_PROTECTOR.get()).build(null)
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RentAcceptorBlockEntity>> RENT_ACCEPTOR =
            BLOCK_ENTITY_TYPES.register("rent_acceptor",
                    () -> BlockEntityType.Builder.of(RentAcceptorBlockEntity::new, BlockRegistry.RENT_ACCEPTOR.get()).build(null));

    /**
     * Register the BlockEntityTypes with the provided event bus.
     */
    public static void register(IEventBus eventBus) {
        BLOCK_ENTITY_TYPES.register(eventBus);
    }
}
