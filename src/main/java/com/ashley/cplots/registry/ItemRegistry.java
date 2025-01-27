package com.ashley.cplots.registry;

import com.ashley.cplots.main.CPlotsRef;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.ashley.cplots.main.CPlots;

public class ItemRegistry {

    // Create a DeferredRegister for Items
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CPlotsRef.MOD_ID);

    // Placeholder item
    public static final RegistryObject<Item> PLACEHOLDER = ITEMS.register("placeholder",
            () -> new Item(new Item.Properties()));

    // Method to register with the mod event bus
    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}