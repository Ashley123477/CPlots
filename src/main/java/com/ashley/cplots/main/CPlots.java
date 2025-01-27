package com.ashley.cplots.main;

import com.ashley.cplots.command.CPlotsCommandBase;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.event.*;
import com.ashley.cplots.file.*;
import com.ashley.cplots.registry.*;
import com.ashley.cplots.tab.CPTab;
import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(CPlotsRef.MOD_ID)
public class CPlots {

    public static boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }


    public static boolean isDebugMode() {
        return true; // Set to true for debugging
    }
    public static final Logger LOGGER = LogUtils.getLogger();

    public CPlots() {
        LOGGER.info("Initializing CPlots...");

        MinecraftForge.EVENT_BUS.addListener(this::onServerStarting);

        CPTab.CREATIVE_TABS.register(FMLJavaModLoadingContext.get().getModEventBus());
        BlockRegistry.BLOCKS.register(FMLJavaModLoadingContext.get().getModEventBus());
        BlockRegistry.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        BlockEntityRegistry.register(FMLJavaModLoadingContext.get().getModEventBus());
        ItemRegistry.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ScreenHandlerTypeRegistry.MENU_TYPES.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.register(new RegionProtectorEvents());
        MinecraftForge.EVENT_BUS.register(new MineGeneratorSuffocationEvent());
        MinecraftForge.EVENT_BUS.register(new MineGeneratorNightVisionEffectEvent());
        MinecraftForge.EVENT_BUS.register(new RegionTeamRentAcceptorsCleanEvents());
        MinecraftForge.EVENT_BUS.register(new RegionProfilesCleanEvents());
        MinecraftForge.EVENT_BUS.register(new TeamRemoveEvents());
        MinecraftForge.EVENT_BUS.register(new CombatLogEvent());

        MinecraftForge.EVENT_BUS.addListener(this::registerDamageSources);

        PacketRegistry.registerPackets();
        ArgumentTypeRegistry.register();
        PlotBlockPlaceLimitFile.init();
        RentAcceptorTypesFile.init();
        RegionTeamsFile.init();
        PlotsFile.init();
        DirtyFile.init();
        PlayerDataFile.init();

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CPlotsConfig.COMMON_SPEC);


        if (isModLoaded("ftbteams")) {
            MinecraftForge.EVENT_BUS.register(new FTBTeamsEventListener());
            FTBTeamsEventListener.registerEvents();
            LOGGER.info("[DEBUG] Registered FTBTeams event listeners.");
        } else {
            LOGGER.warn("[WARNING] FTBTeams not found. Skipping FTBTeams event registration.");
        }

        if (CPlots.isModLoaded("cgm")) {
            MinecraftForge.EVENT_BUS.register(new CGMEventHandler());
        } else {
            LOGGER.warn("[WARNING] CGM not found. Skipping CGM event registration.");
        }

    }
    private void onServerStarting(ServerStartingEvent event) {
        CPlotsCommandBase.register(event.getServer().getCommands().getDispatcher());
        LOGGER.info("Commands registered.");
    }

    private void registerDamageSources(ServerStartingEvent event) {
        DamageSourceRegistry.registerDamageSources(event.getServer());
        LOGGER.info("Custom damage sources registered.");
    }
}