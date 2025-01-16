package com.ashley.cplots.registry;

import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.screen.menu.MineGeneratorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Handles setting up the Menu Types for the mod.
 */
public class ScreenHandlerTypeRegistry {

    // Deferred Register for MenuType (Screen Handlers)
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(ForgeRegistries.MENU_TYPES, CPlotsRef.MODID);

    // MenuType registrations
    //public static final RegistryObject<MenuType<MenuRentAcceptor>> RENT_ACCEPTOR =
    //        MENU_TYPES.register("rent_acceptor", () -> IForgeMenuType.create((windowId, inv, buf) -> {
    //            BlockPos pos = buf.readBlockPos();
    //            return new MenuRentAcceptor(windowId, inv, pos);
    //        }));

    public static final RegistryObject<MenuType<MineGeneratorMenu>> MINE_GENERATOR =
            MENU_TYPES.register("mine_generator", () -> IForgeMenuType.create((windowId, inv, buf) -> {
                BlockPos pos = buf.readBlockPos();
                return new MineGeneratorMenu(windowId, inv, pos);
            }));

    /**
     * Initializes the registration process by attaching to the mod event bus.
     *
     * @param modEventBus The event bus for the mod.
     */
    public static void init(IEventBus modEventBus) {
        MENU_TYPES.register(modEventBus);
        CPlots.LOGGER.info("Registering Menu Types...");
    }
}
