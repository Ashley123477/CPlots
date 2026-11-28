package com.ashley.cplots.test;

import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.screen.PlotBoundaryConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import java.nio.file.Files;
import java.nio.file.Path;

/** Opt-in GUI and client-file validation without opening/creating a world. Excluded from release. */
@EventBusSubscriber(modid="cplots", value=Dist.CLIENT)
public final class BoundaryConfigClientValidation {
    private static int phase, ticks;
    private static boolean saving;
    private static PlotBoundaryConfigScreen screen;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("cplots.boundaryConfigValidation") || saving) return;
        var mc=Minecraft.getInstance();
        try {
            if (phase==0) {
                if(mc.screen==null || mc.getOverlay()!=null) return;
                boolean reload=Boolean.getBoolean("cplots.boundaryConfigReload");
                check(CPlotsConfig.CLIENT.showPlotBoundaries.get()==!reload,"toggle file reload/default");
                check(CPlotsConfig.CLIENT.boundaryDistance.get()==(reload?3:0),"distance file reload/default");
                var container=ModList.get().getModContainerById("cplots").orElseThrow();
                var factory=IConfigScreenFactory.getForMod(container.getModInfo()).orElseThrow();
                mc.getWindow().setWindowed(854,480);
                mc.options.guiScale().set(2); mc.resizeDisplay();
                screen=(PlotBoundaryConfigScreen)factory.createScreen(container,mc.screen);
                mc.setScreen(screen); phase=1; ticks=0; return;
            }
            if(++ticks<15) return;
            if(phase==1) {
                screenshot(mc,Boolean.getBoolean("cplots.boundaryConfigReload")?"config-reloaded.png":"config-defaults.png",()->{
                    if(Boolean.getBoolean("cplots.boundaryConfigReload")) {
                        CPlotsConfig.CLIENT.showPlotBoundaries.set(true);
                        CPlotsConfig.CLIENT.boundaryDistance.set(0);
                        screen.onClose(); finish(mc,"reload");
                    } else {
                        var toggle=(Button)screen.children().stream().filter(w->w instanceof Button b && b.getMessage().getString().startsWith("Show plot")).findFirst().orElseThrow();
                        toggle.onPress();
                        var slider=(AbstractSliderButton)screen.children().stream().filter(w->w instanceof AbstractSliderButton).findFirst().orElseThrow();
                        slider.onClick(slider.getX()+4+(slider.getWidth()-8)*3.0/32,slider.getY()+10);
                        check(!CPlotsConfig.CLIENT.showPlotBoundaries.get(),"live toggle");
                        check(CPlotsConfig.CLIENT.boundaryDistance.get()==3,"live distance");
                        phase=2; ticks=0;
                    }
                });
            } else if(phase==2) {
                screenshot(mc,"config-edited.png",()->{
                    screen.onClose();
                    String config=Files.readString(mc.gameDirectory.toPath().resolve("config/cplots-client.toml"));
                    check(config.contains("showPlotBoundaries = false"),"saved toggle");
                    check(config.contains("boundaryDistance = 3"),"saved distance");
                    finish(mc,"save");
                });
            }
        } catch(Throwable failure) { fail(mc,failure); }
    }
    private interface Checked { void run() throws Exception; }
    private static void screenshot(Minecraft mc,String filename,Checked next) {
        saving=true;
        Screenshot.grab(mc.gameDirectory,filename,mc.getMainRenderTarget(),message->mc.execute(()->{
            try { saving=false; next.run(); } catch(Throwable failure) { fail(mc,failure); }
        }));
    }
    private static void check(boolean condition,String label) {
        if(!condition) throw new AssertionError(label);
    }
    private static void finish(Minecraft mc,String stage) throws Exception {
        Files.writeString(mc.gameDirectory.toPath().resolve("boundary-config-"+stage+".txt"),
                "PASS: native Mods config factory; rendered GUI; live settings; client TOML "+stage+"; no world opened.\n");
        System.out.println("CPlots boundary config validation PASSED: "+stage);
        saving=true; mc.stop();
    }
    private static void fail(Minecraft mc,Throwable failure) {
        try { Files.writeString(mc.gameDirectory.toPath().resolve("boundary-config-failure.txt"),failure.toString()); }
        catch(Exception ignored) {}
        System.err.println("CPlots boundary config validation FAILED: "+failure);
        saving=true; mc.stop();
    }
}
