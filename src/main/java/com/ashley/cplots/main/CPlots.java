package com.ashley.cplots.main;
import com.ashley.cplots.command.CPlotsCommandBase;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.event.*;
import com.ashley.cplots.file.*;
import com.ashley.cplots.registry.*;
import com.ashley.cplots.tab.CPTab;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;
@Mod(CPlotsRef.MOD_ID)
public class CPlots {
    public static final Logger LOGGER = LogUtils.getLogger();
    public static boolean isModLoaded(String modId) { return ModList.get().isLoaded(modId); }
    public static boolean isDebugMode() { return false; }
    public CPlots(IEventBus bus, ModContainer container) {
        CPTab.CREATIVE_TABS.register(bus);
        BlockRegistry.BLOCKS.register(bus);
        BlockRegistry.ITEMS.register(bus);
        BlockEntityRegistry.register(bus);
        ScreenHandlerTypeRegistry.MENU_TYPES.register(bus);
        bus.addListener(PacketRegistry::registerPackets);
        ArgumentTypeRegistry.register(bus);
        NeoForge.EVENT_BUS.register(new RegionProtectorEvents());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AddReloadListenerEvent event) ->
                event.addListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager ->
                        com.ashley.cplots.api.util.helper.PlotTemplateSafety.resourceRevision++));
        NeoForge.EVENT_BUS.register(new MineGeneratorSuffocationEvent());
        NeoForge.EVENT_BUS.register(new MineGeneratorNightVisionEffectEvent());
        NeoForge.EVENT_BUS.addListener(com.ashley.cplots.api.util.helper.MineRegions::tickWork);
        NeoForge.EVENT_BUS.register(new RegionTeamRentAcceptorsCleanEvents());
        NeoForge.EVENT_BUS.register(new RegionProfilesCleanEvents());
        NeoForge.EVENT_BUS.register(new com.ashley.cplots.persistence.PersistentPlots());
        NeoForge.EVENT_BUS.register(new com.ashley.cplots.compat.EconomyPlots());
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(com.ashley.cplots.compat.EconomyPlots::register));
        NeoForge.EVENT_BUS.register(new CombatLogEvent());
        NeoForge.EVENT_BUS.register(PlayerDataEvents.class);
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        container.registerConfig(ModConfig.Type.COMMON, CPlotsConfig.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, CPlotsConfig.CLIENT_SPEC);
        if (isModLoaded("ftbteams")) {
            FTBTeamsEventListener.registerEvents();
        }
        if (isModLoaded("cgm")) CGMEventHandler.register();
        if (isModLoaded("tacz")) com.ashley.cplots.compat.TaczProtection.register();
    }
    private void onServerStarting(ServerStartingEvent event) {
        com.ashley.cplots.api.util.helper.FileHelper.configure(event.getServer());
        com.ashley.cplots.api.util.helper.MineRegions.clear();
        PlotBlockPlaceLimitFile.init();
        RentAcceptorTypesFile.init();
        RegionTeamsFile.init();
        PlotsFile.init();
        DirtyFile.init();
        PlotsFile.startup(event.getServer());
        PlayerDataFile.init();
        CPlotsCommandBase.register(event.getServer().getCommands().getDispatcher());
        DamageSourceRegistry.registerDamageSources(event.getServer());
        if (isModLoaded("ftbteams")) FTBTeamsEventListener.syncExistingTeams();
        com.ashley.cplots.persistence.PersistentPlots.start(event.getServer());
    }
    private void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        PlotsFile.stop();
        com.ashley.cplots.persistence.PersistentPlots.stop();
        com.ashley.cplots.compat.EconomyPlots.clear();
        com.ashley.cplots.api.util.helper.MineRegions.clear();
        com.ashley.cplots.api.util.helper.RegionHelper.allProfiles.clear();
    }
}

