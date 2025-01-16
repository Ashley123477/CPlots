package com.ashley.cplots.main;

import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.registry.*;
import com.ashley.cplots.tab.CPTab;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(CPlotsRef.MODID)
public class CPlots {

    public static boolean isDebugMode() {
        return true; // Set to true for debugging
    }
    public static final Logger LOGGER = LogUtils.getLogger();

    public CPlots() {

        CPTab.CREATIVE_TABS.register(FMLJavaModLoadingContext.get().getModEventBus());
        BlockRegistry.BLOCKS.register(FMLJavaModLoadingContext.get().getModEventBus());
        BlockRegistry.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        BlockEntityRegistry.register(FMLJavaModLoadingContext.get().getModEventBus());
        ItemRegistry.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ScreenHandlerTypeRegistry.MENU_TYPES.register(FMLJavaModLoadingContext.get().getModEventBus());

        PacketRegistry.registerPackets();

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CPlotsConfig.COMMON_SPEC);

        System.out.println("Main class loaded for mod: " + CPlotsRef.MODID);
    }
}