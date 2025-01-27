package com.ashley.cplots.main;

import com.ashley.cplots.client.MineGeneratorRender;
import com.ashley.cplots.client.RegionProtectorRender;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.registry.ScreenHandlerTypeRegistry;
import com.ashley.cplots.screen.MineGeneratorScreen;
import com.ashley.cplots.screen.RentAcceptorScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "cplots", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class CPlotsClient {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Register Screens
        MenuScreens.register(ScreenHandlerTypeRegistry.MINE_GENERATOR.get(), MineGeneratorScreen::new);
        MenuScreens.register(ScreenHandlerTypeRegistry.RENT_ACCEPTOR.get(), RentAcceptorScreen::new);

        BlockEntityRenderers.register(BlockEntityRegistry.MINE_GENERATOR.get(), MineGeneratorRender::new);
        BlockEntityRenderers.register(BlockEntityRegistry.REGION_PROTECTOR.get(), RegionProtectorRender::new);

        // Add any additional client-side setups here
        System.out.println("CPlots Client setup completed!");
    }
}
