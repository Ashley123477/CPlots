package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.packet.RentAcceptorPacket;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.screen.RentAcceptorScreenOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import io.netty.buffer.Unpooled;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.Files;
import java.util.*;

/** Opt-in checks against the actual editor and native EditBoxes; no world or connection is opened. */
@EventBusSubscriber(modid="cplots",value=Dist.CLIENT)
public final class RentOptionsClientValidation {
    private static int phase,ticks,checks;
    private static boolean saving;
    private static Preview preview;
    private static final class Preview extends RentAcceptorScreenOptions {
        final List<RentAcceptorPacket> packets=new ArrayList<>();
        Preview(RentAcceptorBlockEntity rent) { super(null,InteractionHand.MAIN_HAND,rent); }
        @Override protected void sendOptions(RentAcceptorPacket packet) { packets.add(packet); }
    }
    private static RentAcceptorBlockEntity fixture(String key) {
        var rent=new RentAcceptorBlockEntity(BlockPos.ZERO,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        rent.fileKey=key; rent.rentType="Residential"; rent.maxRentHours=1; rent.costToFillRentTime=321; rent.plotResetTimeSeconds=60; return rent;
    }
    private static Preview show(Minecraft mc,String key) { var screen=new Preview(fixture(key)); mc.setScreen(screen); return screen; }
    private static EditBox box(Preview screen,String name) throws Exception {
        var field=RentAcceptorScreenOptions.class.getDeclaredField(name); field.setAccessible(true); return (EditBox)field.get(screen);
    }
    private static String error(Preview screen) throws Exception {
        var field=RentAcceptorScreenOptions.class.getDeclaredField("validationError"); field.setAccessible(true); return (String)field.get(screen);
    }
    private static void check(boolean success,String message) { if(!success) throw new AssertionError(message); }
    private static String key(RentAcceptorPacket packet) {
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try { packet.toBytes(buffer); buffer.readUtf(100); buffer.skipBytes(12+4+8); buffer.readUtf(100); return buffer.readUtf(100); }
        finally { buffer.release(); }
    }
    private static void validate(Minecraft mc) throws Exception {
        for(String field:List.of("costToFillRentTimeBox","plotResetTimeBox","maxRentTimeBox")) {
            var invalid=field.equals("costToFillRentTimeBox") ? List.of("","bad","1,000","9223372036854775808","-1")
                    : field.equals("plotResetTimeBox") ? List.of("","delay","60s","2147483648","-1")
                    : List.of("","NaN","Infinity","0","-1","1000000","1e-99");
            for(String value:invalid) {
                var screen=show(mc,"room"); box(screen,field).setValue(value); screen.keyPressed(257,0,0);
                check(screen.packets.isEmpty(),"Invalid input sent a settings packet: "+field+"="+value);
                check(!error(screen).isEmpty(),"Invalid input has no visible error");
                check(box(screen,field).getValue().equals(value),"Rejected text was rewritten");
                check(screen.getFocused()==box(screen,field),"Rejected field was not focused"); checks++;
            }
        }
        for(String value:List.of("x".repeat(64),"x".repeat(65),"x".repeat(100),"界".repeat(100),"😀".repeat(50),"")) {
            var screen=show(mc,value); check(box(screen,"fileKeyBox").getValue().equals(value),"Editor truncated supported key");
            screen.keyPressed(257,0,0); check(screen.packets.size()==1 && key(screen.packets.getFirst()).equals(value),"Submission used a key prefix"); checks++;
        }
        for(String legacy:List.of("x".repeat(101),"x".repeat(512)," room")) {
            var rent=fixture(legacy); var screen=new Preview(rent); mc.setScreen(screen);
            check(box(screen,"fileKeyBox").getValue().equals(legacy),"Editor truncated saved legacy key");
            screen.keyPressed(257,0,0); check(screen.packets.isEmpty() && !error(screen).isEmpty(),"Oversized/invalid legacy key was submitted");
            screen.resize(mc,screen.width,screen.height);
            check(box(screen,"fileKeyBox").getValue().equals(legacy),"Resize truncated legacy key");
            check(rent.fileKey.equals(legacy),"Opening editor mutated saved key");
            box(screen,"fileKeyBox").setValue("room"); screen.keyPressed(335,0,0);
            check(screen.packets.size()==1 && key(screen.packets.getFirst()).equals("room") && error(screen).isEmpty(),"Explicit legacy key repair failed"); checks++;
        }
        var screen=show(mc,"room"); box(screen,"costToFillRentTimeBox").setValue("0"); box(screen,"plotResetTimeBox").setValue("0");
        screen.keyPressed(335,0,0); check(screen.packets.size()==1 && error(screen).isEmpty(),"Explicit zero terms were rejected"); checks++;
        screen=show(mc,"room"); box(screen,"costToFillRentTimeBox").setValue(Long.toString(Long.MAX_VALUE));
        box(screen,"plotResetTimeBox").setValue(Integer.toString(Integer.MAX_VALUE)); screen.keyPressed(257,0,0);
        check(screen.packets.size()==1 && error(screen).isEmpty(),"Maximum supported terms were rejected"); checks++;
        preview=show(mc,"x".repeat(65)); box(preview,"costToFillRentTimeBox").setValue("not a price"); preview.keyPressed(257,0,0);
        mc.getWindow().setWindowed(854,480); mc.options.guiScale().set(2); mc.resizeDisplay();
        check(box(preview,"costToFillRentTimeBox").getValue().equals("not a price") && !error(preview).isEmpty(),"Resize discarded invalid input/error");
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!Boolean.getBoolean("cplots.rentOptionsValidation") || saving) return;
        var mc=Minecraft.getInstance();
        try {
            if(phase==0) {
                if(mc.screen==null || mc.getOverlay()!=null) return;
                validate(mc); phase=1; ticks=0; return;
            }
            if(++ticks<12) return;
            if(phase==1) screenshot(mc,"rent-options-invalid.png",()->{
                box(preview,"costToFillRentTimeBox").setValue("321"); box(preview,"fileKeyBox").setValue("x".repeat(100));
                preview.keyPressed(335,0,0); check(preview.packets.size()==1 && error(preview).isEmpty(),"Corrected form did not submit");
                mc.getWindow().setWindowed(640,480); mc.resizeDisplay();
                check(box(preview,"fileKeyBox").getValue().length()==100,"Resize truncated corrected key"); phase=2; ticks=0;
            });
            else screenshot(mc,"rent-options-corrected.png",()->{
                checks++; Files.writeString(mc.gameDirectory.toPath().resolve("rent-options-validation.txt"),"PASS: "+checks+" native editor cases; invalid submissions send no packet; supported and legacy keys preserved; explicit repair; rendered error/corrected screenshots. No world opened.\n");
                System.out.println("CPlots rent options validation PASSED: "+checks+" cases"); saving=true; mc.stop();
            });
        } catch(Throwable failure) {
            failure.printStackTrace(); System.err.println("CPlots rent options validation FAILED: "+failure);
            try { Files.writeString(mc.gameDirectory.toPath().resolve("rent-options-validation.txt"),"FAIL: "+failure); } catch(Exception ignored) {}
            saving=true; mc.stop();
        }
    }
    private interface Checked { void run() throws Exception; }
    private static void screenshot(Minecraft mc,String name,Checked next) {
        saving=true;
        Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),message->mc.execute(()->{
            try { saving=false; next.run(); } catch(Exception failure) { throw new RuntimeException(failure); }
        }));
    }
}
