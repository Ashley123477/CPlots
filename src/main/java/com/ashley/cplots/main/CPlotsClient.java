package com.ashley.cplots.main;
import com.ashley.cplots.client.MineGeneratorRender;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.registry.ScreenHandlerTypeRegistry;
import com.ashley.cplots.screen.MineGeneratorScreen;
import com.ashley.cplots.screen.RentAcceptorScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
@EventBusSubscriber(modid = "cplots", value = Dist.CLIENT)
public class CPlotsClient {
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ScreenHandlerTypeRegistry.MINE_GENERATOR.get(), MineGeneratorScreen::new);
        event.register(ScreenHandlerTypeRegistry.RENT_ACCEPTOR.get(), RentAcceptorScreen::new);
    }
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockEntityRegistry.MINE_GENERATOR.get(), MineGeneratorRender::new);
    }
    @SubscribeEvent
    public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        net.neoforged.fml.ModList.get().getModContainerById("cplots").orElseThrow()
                .registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                        (container, parent) -> new com.ashley.cplots.screen.PlotBoundaryConfigScreen(parent));
    }
}
