package com.ashley.cplots.test;

import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.screen.*;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.*;
import java.util.*;

/** Opt-in renderer validation. No world is opened; excluded from release JARs. */
@EventBusSubscriber(modid="cplots",value=Dist.CLIENT)
public final class RentLayoutClientValidation {
    private static final int[][] SIZES={{640,480,1},{640,480,2},{854,480,2},{960,720,3},
            {1280,960,4},{1280,720,3},{426,300,1},{320,240,1}};
    private static final List<Map<String,Object>> results=new ArrayList<>();
    private static int index=-1,settle;
    private static boolean saving;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!Boolean.getBoolean("cplots.rentLayoutValidation")) return;
        var mc=Minecraft.getInstance();
        if(index==-1) {
            if(mc.screen==null || mc.getOverlay()!=null) return;
            index=0; show(mc); return;
        }
        if(saving || ++settle<12) return;
        try {
            var preview=(Preview)mc.screen;
            preview.verify();
            String name=String.format("rent-status-%02d-%dx%d-scale%d-%s.png",index,mc.getWindow().getWidth(),
                    mc.getWindow().getHeight(),(int)mc.getWindow().getGuiScale(),index%2==0 ? "no-countdown" : "countdown");
            results.add(preview.result(name)); saving=true;
            Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),message -> mc.execute(() -> {
                try {
                    index++;
                    if(index==SIZES.length*2) {
                        Files.writeString(mc.gameDirectory.toPath().resolve("rent-layout-validation.json"),
                                new GsonBuilder().setPrettyPrinting().create().toJson(results));
                        System.out.println("CPlots rent layout validation passed: "+results.size()+" scenarios");
                        mc.stop();
                    } else { saving=false; show(mc); }
                } catch(Exception failure) { fail(mc,failure); }
            }));
        } catch(Exception failure) { fail(mc,failure); }
    }
    private static void fail(Minecraft mc,Exception failure) {
        System.err.println("CPlots rent layout validation FAILED: "+failure); failure.printStackTrace(); mc.stop();
    }
    private static void show(Minecraft mc) {
        int[] size=SIZES[index/2];
        mc.getWindow().setWindowed(size[0],size[1]); mc.options.guiScale().set(size[2]); mc.resizeDisplay();
        mc.setScreen(new Preview(index%2==1,index>=12)); settle=0;
    }
    private static final class Preview extends Screen {
        private final boolean countdown,longWarning;
        private RentStatusText status;
        private RentStatusLayout layout;
        Preview(boolean countdown,boolean longWarning) {
            super(Component.literal("Rent status layout validation")); this.countdown=countdown; this.longWarning=longWarning;
        }
        @Override protected void init() {
            String warning=longWarning ? "Create an FTB Teams party before renting. This longer warning must wrap within the window without overlapping the rental limit, inventory or Load Plot button."
                    : "Create an FTB Teams party before renting";
            status=new RentStatusText(font,RentStatusLayout.textWidth(width),countdown ? "Plot will reset in: 0d | 0h | 0m | 45s" : "",
                    "Residential: 0 / 3",warning);
            layout=RentStatusLayout.calculate(width,height,176,136,font.lineHeight,status.lines().size(),longWarning,countdown);
            addRenderableWidget(new SmoothButton(layout.panelX()+8,layout.panelY()+17,70,Component.literal("Pay Rent"),b -> {}));
            addRenderableWidget(new SmoothButton(layout.panelX()+98,layout.panelY()+17,70,Component.literal("Stop Rent"),b -> {}));
            if(countdown) addRenderableWidget(new SmoothButton(layout.panelX()+53,layout.loadButtonY(),70,Component.literal("Load Plot"),b -> {}));
        }
        @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
            graphics.fill(0,0,width,height,0xFF202028);
            graphics.blit(ResourceLocation.fromNamespaceAndPath("cplots","textures/gui/rent_acceptor.png"),
                    layout.panelX(),layout.panelY(),0,0,176,136);
            graphics.drawString(font,"Rent Acceptor",layout.panelX()+8,layout.panelY()+6,4210752,false);
            if(longWarning) graphics.drawCenteredString(font,"Fixture Team",width/2,layout.panelY()+137,0xFFFFFF);
            status.render(graphics,font,width,layout);
            super.render(graphics,mouseX,mouseY,partialTick);
        }
        @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
            // The preview already rendered its background; don't blur the status/container afterward.
        }
        void verify() {
            if(layout.statusY()<0 || layout.panelY()+136+layout.footerHeight()>height) throw new IllegalStateException("Layout leaves viewport");
            for(int i=0;i<status.lines().size();i++) {
                if(font.width(status.lines().get(i).text())>layout.textWidth()) throw new IllegalStateException("Unwrapped status line");
                double bottom=layout.statusY()+(i*layout.lineStep()+font.lineHeight)*layout.textScale();
                if(bottom>layout.panelY()-RentStatusLayout.CONTAINER_GAP+0.01) throw new IllegalStateException("Status enters container");
            }
            if(countdown && layout.loadButtonY()<layout.panelY()+136+(longWarning?11:0)+9) throw new IllegalStateException("Load Plot overlaps footer");
        }
        Map<String,Object> result(String screenshot) {
            var result=new LinkedHashMap<String,Object>();
            result.put("screenshot",screenshot); result.put("guiWidth",width); result.put("guiHeight",height);
            result.put("guiScale",Minecraft.getInstance().getWindow().getGuiScale());
            result.put("countdown",countdown); result.put("longWarning",longWarning);
            result.put("wrappedLineWidths",status.lines().stream().map(line -> font.width(line.text())).toList());
            result.put("layout",layout); return result;
        }
    }
}
