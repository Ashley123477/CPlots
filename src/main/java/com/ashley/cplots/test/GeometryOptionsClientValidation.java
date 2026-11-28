package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.screen.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.util.*;

/** Native widget/resize checks, opt-in and excluded from release archives. No world is opened. */
@EventBusSubscriber(modid = "cplots", value = Dist.CLIENT)
public final class GeometryOptionsClientValidation {
    private static final List<String> FIELDS = List.of("regionOffsetXBox", "regionOffsetYBox", "regionOffsetZBox",
            "regionSizeXBox", "regionSizeYBox", "regionSizeZBox");
    private static int phase, ticks, checks;
    private static boolean saving;
    private static final class Protector extends RegionProtectorOptionsScreen {
        final List<RegionProtectorPacket> packets = new ArrayList<>();
        Protector(RegionProtectorBlockEntity block) { super(null, InteractionHand.MAIN_HAND, block); }
        @Override protected void sendOptions(RegionProtectorPacket packet) { packets.add(packet); }
    }
    private static final class Mine extends MineGeneratorScreenOptions {
        final List<MineGeneratorPacket> packets = new ArrayList<>();
        Mine(MineGeneratorBlockEntity block) { super(null, InteractionHand.MAIN_HAND, block); }
        @Override protected void sendOptions(MineGeneratorPacket packet) { packets.add(packet); }
    }
    private static Screen preview;
    private static RegionProtectorBlockEntity protectorBlock() {
        return new RegionProtectorBlockEntity(BlockPos.ZERO, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
    }
    private static MineGeneratorBlockEntity mineBlock() {
        return new MineGeneratorBlockEntity(BlockPos.ZERO, BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
    }
    private static Screen show(Minecraft mc, boolean mine) {
        Screen screen = mine ? new Mine(mineBlock()) : new Protector(protectorBlock()); mc.setScreen(screen); return screen;
    }
    private static Object field(Screen screen, String name) throws Exception {
        var field = screen.getClass().getSuperclass().getDeclaredField(name); field.setAccessible(true); return field.get(screen);
    }
    private static EditBox box(Screen screen, String name) throws Exception { return (EditBox) field(screen, name); }
    private static GeometryOptionsEditor editor(Screen screen) throws Exception { return (GeometryOptionsEditor) field(screen, "editor"); }
    private static int packets(Screen screen) { return screen instanceof Mine m ? m.packets.size() : ((Protector) screen).packets.size(); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static List<String> fields(boolean mine) {
        var fields = new ArrayList<>(FIELDS); if (!mine) fields.add("priorityBox"); return fields;
    }
    private static List<String> text(Screen screen, boolean mine) throws Exception {
        var result = new ArrayList<String>(); for (String name : fields(mine)) result.add(box(screen, name).getValue()); return result;
    }
    private static void invalid(Minecraft mc, boolean mine, String name, String value) throws Exception {
        Screen screen = show(mc, mine); box(screen, name).setValue(value); var before = text(screen, mine);
        screen.keyPressed(257, 0, 0);
        if (mine) ((SmoothButton) field(screen, "outerLayerToggle")).onPress();
        check(packets(screen) == 0, "Rejected input sent a packet: " + name + "=" + value);
        check(!editor(screen).message().isEmpty(), "Invalid input has no visible error");
        check(screen.getFocused() == box(screen, name), "Wrong invalid field focused");
        screen.resize(mc, screen.width, screen.height); screen.tick();
        check(text(screen, mine).equals(before), "Invalid text changed after resize/tick");
        check(!editor(screen).message().isEmpty(), "Resize discarded validation feedback");
        if (mine) check(!((MineGeneratorBlockEntity) field(screen, "mineGenerator")).hasOuterLayer(), "Rejected toggle changed local shell state");
        checks++;
    }
    private static void packet(Screen screen) {
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            BlockPos expectedOffset = new BlockPos(-12, 0, 3), expectedSize = new BlockPos(1, 2, 3);
            if (screen instanceof Mine mine) {
                check(mine.packets.size() == 1, "Valid mine form did not send exactly one packet");
                mine.packets.getFirst().toBytes(bytes); bytes.readUtf(20); bytes.readBlockPos();
                check(new BlockPos(bytes.readInt(), bytes.readInt(), bytes.readInt()).equals(expectedOffset)
                        && bytes.readBlockPos().equals(expectedSize), "Mine packet changed geometry");
            } else {
                var protector = (Protector) screen; check(protector.packets.size() == 2, "Valid protector form did not send both packets");
                protector.packets.getFirst().toBytes(bytes); bytes.readUtf(14); bytes.skipBytes(12);
                check(new BlockPos(bytes.readInt(), bytes.readInt(), bytes.readInt()).equals(expectedOffset), "Protector packet changed offset");
                check(new BlockPos(bytes.readInt(), bytes.readInt(), bytes.readInt()).equals(expectedSize), "Protector packet changed size");
                bytes.clear(); protector.packets.get(1).toBytes(bytes); bytes.readUtf(14); bytes.skipBytes(36);
                check(bytes.readInt() == -7, "Protector packet changed priority");
            }
        } finally { bytes.release(); }
    }
    private static void validate(Minecraft mc) throws Exception {
        for (boolean mine : new boolean[]{false, true}) {
            for (String name : fields(mine)) {
                for (String invalid : List.of("", "bad", "1.5", "2147483648", "-2147483649")) invalid(mc, mine, name, invalid);
                if (name.startsWith("regionSize")) for (String invalid : List.of("0", "-1", "257")) invalid(mc, mine, name, invalid);
            }
            if (!mine) for (String invalid : List.of("-1000001", "1000001")) invalid(mc, false, "priorityBox", invalid);
            Screen screen = show(mc, mine); String[] values = {" -12 ", "0", "3", "1", "2", "3", "-7"};
            for (int i = 0; i < fields(mine).size(); i++) box(screen, fields(mine).get(i)).setValue(values[i]);
            var pending = text(screen, mine);
            for (int scale : new int[]{1, 2, 3}) {
                mc.getWindow().setWindowed(960, 720); mc.options.guiScale().set(scale); mc.resizeDisplay(); screen.tick();
                check(text(screen, mine).equals(pending) && packets(screen) == 0, "Resize/GUI scale discarded or submitted pending edits"); checks++;
            }
            screen.keyPressed(335, 0, 0); check(editor(screen).message().isEmpty(), "Valid signed/zero geometry rejected"); packet(screen); checks++;
        }
        // Valid relative offsets can exceed the packed BlockPos range used by absolute positions.
        for (int sign : new int[]{1, -1}) {
            var distant = new Mine(new MineGeneratorBlockEntity(new BlockPos(-20_000_000 * sign, 64, 0),
                    BlockRegistry.MINE_GENERATOR.get().defaultBlockState()));
            mc.setScreen(distant); box(distant, "regionOffsetXBox").setValue(Integer.toString(40_000_000 * sign));
            distant.keyPressed(335, 0, 0);
            check(distant.packets.size() == 1 && editor(distant).message().isEmpty(), "Valid distant offset was not submitted");
            var bytes = new FriendlyByteBuf(Unpooled.buffer());
            try {
                distant.packets.getFirst().toBytes(bytes); bytes.readUtf(20); bytes.readBlockPos();
                check(bytes.readInt() == 40_000_000 * sign, "Editor packet truncated distant offset");
            } finally { bytes.release(); }
            checks++;
        }
        // A snapshot arriving while typing must preserve edited axes and refresh untouched axes.
        var block = mineBlock(); var mine = new Mine(block); mc.setScreen(mine);
        box(mine, "regionOffsetXBox").setValue("123");
        block.setRegionOffset(new Location(null, 10, 20, 30)); mine.tick();
        check(box(mine, "regionOffsetXBox").getValue().equals("123"), "Incoming state overwrote pending edit");
        check(box(mine, "regionOffsetYBox").getValue().equals("20") && box(mine, "regionOffsetZBox").getValue().equals("30"), "Untouched fields did not refresh");
        mine.resize(mc, mine.width, mine.height); mine.tick();
        check(box(mine, "regionOffsetXBox").getValue().equals("123"), "Resize/tick lost pending edit after update"); checks++;
        // A valid shell toggle submits its geometry; an invalid toggle was covered above.
        mine = (Mine) show(mc, true); ((SmoothButton) field(mine, "outerLayerToggle")).onPress();
        check(mine.packets.size() == 1 && ((MineGeneratorBlockEntity) field(mine, "mineGenerator")).hasOuterLayer(), "Valid shell toggle failed"); checks++;
        // Volume is a server operation bound, separate from each size-axis limit.
        mine = (Mine) show(mc, true);
        for (String name : List.of("regionSizeXBox", "regionSizeYBox", "regionSizeZBox")) box(mine, name).setValue("101");
        mine.keyPressed(257, 0, 0); check(mine.packets.isEmpty() && !editor(mine).message().isEmpty(), "Oversized mine volume submitted"); checks++;
        preview = show(mc, false); box(preview, "regionOffsetXBox").setValue("bad"); preview.keyPressed(257, 0, 0);
        mc.getWindow().setWindowed(854, 480); mc.options.guiScale().set(2); mc.resizeDisplay();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("cplots.geometryOptionsValidation") || saving) return;
        var mc = Minecraft.getInstance();
        try {
            if (phase == 0) {
                if (mc.screen == null || mc.getOverlay() != null) return;
                validate(mc); phase = 1; ticks = 0; return;
            }
            if (++ticks < 12) return;
            if (phase == 1) screenshot(mc, "protector-geometry-invalid.png", () -> {
                box(preview, "regionOffsetXBox").setValue("0"); preview.keyPressed(335, 0, 0);
                check(packets(preview) == 2 && editor(preview).message().isEmpty(), "Correction did not submit protector form"); checks++;
                preview = show(mc, true); box(preview, "regionSizeZBox").setValue("0");
                ((SmoothButton) field(preview, "outerLayerToggle")).onPress();
                mc.getWindow().setWindowed(640, 480); mc.resizeDisplay(); phase = 2; ticks = 0;
            });
            else screenshot(mc, "mine-geometry-invalid.png", () -> {
                box(preview, "regionSizeZBox").setValue("16"); preview.keyPressed(335, 0, 0);
                check(packets(preview) == 1 && editor(preview).message().isEmpty(), "Correction did not submit mine form"); checks++;
                Files.writeString(mc.gameDirectory.toPath().resolve("geometry-options-validation.txt"), "PASS: " + checks + " native editor cases; malformed/range checks; no rejected packets/toggles; resize/scale preservation; server updates; correction and packet contents. No world opened.\n");
                System.out.println("CPlots geometry options validation PASSED: " + checks + " cases"); saving = true; mc.stop();
            });
        } catch (Throwable failure) { fail(mc, failure); }
    }
    private static void fail(Minecraft mc, Throwable failure) {
        failure.printStackTrace(); System.err.println("CPlots geometry options validation FAILED: " + failure);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("geometry-options-validation.txt"), "FAIL: " + failure); } catch (Exception ignored) {}
        saving = true; mc.stop();
    }
    private interface Checked { void run() throws Exception; }
    private static void screenshot(Minecraft mc, String name, Checked next) {
        saving = true;
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), message -> mc.execute(() -> {
            try { saving = false; next.run(); } catch (Throwable failure) { fail(mc, failure); }
        }));
    }
}
