package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.screen.GeometryOptionsInput;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@GameTestHolder("cplots") @PrefixGameTestTemplate(false)
public final class GeometryOptionsGameTests {
    private static final class Operator extends ServerPlayer {
        Operator(ServerLevel level, BlockPos pos) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "geometry_operator"), ClientInformation.createDefault());
            setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        }
        @Override public boolean isCreative() { return true; }
        @Override public boolean hasPermissions(int permission) { return true; }
        @Override public void sendSystemMessage(Component message) {}
    }
    private static NetworkEvent.Context context(Operator operator) {
        var payload = (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(), new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> {
            if (method.getName().equals("player")) return operator;
            if (method.getName().equals("enqueueWork")) { ((Runnable) args[0]).run(); return CompletableFuture.completedFuture(null); }
            throw new UnsupportedOperationException(method.getName());
        });
        return new NetworkEvent.Context(payload);
    }
    private static void send(Operator operator, RegionProtectorPacket packet) {
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try { packet.toBytes(bytes); new RegionProtectorPacket(bytes).handle(() -> context(operator)); }
        finally { bytes.release(); }
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void validatedGeometryAppliesThroughBothNativePacketHandlers(GameTestHelper h) {
        var level = h.getLevel(); var protectorPos = h.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(protectorPos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        var protector = (RegionProtectorBlockEntity) level.getBlockEntity(protectorPos);
        var values = GeometryOptionsInput.parse(level, protectorPos, new String[]{"-2", "0", "3", "4", "5", "6"}, "-17", false);
        var operator = new Operator(level, protectorPos);
        send(operator, new RegionProtectorPacket("synclocations", protectorPos, values.offset(), values.size()));
        send(operator, new RegionProtectorPacket("syncpriority", protectorPos, values.priority()));
        h.assertTrue(protector.profile.getOffset().getBlockPos().equals(values.offset())
                && protector.profile.getSize().getBlockPos().equals(values.size()) && protector.profile.getPriority() == -17, "Validated protector options were rejected/changed by server");
        var minePos = h.absolutePos(new BlockPos(3, 2, 1)); level.setBlockAndUpdate(minePos, BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        var mine = (MineGeneratorBlockEntity) level.getBlockEntity(minePos);
        values = GeometryOptionsInput.parse(level, minePos, new String[]{"-2", "0", "3", "4", "5", "6"}, null, true);
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new MineGeneratorPacket("syncregion", minePos, values.offset(), values.size(), true).toBytes(bytes);
            new MineGeneratorPacket(bytes).handle(() -> context(operator));
        } finally { bytes.release(); }
        h.assertTrue(mine.getRegionOffset().equals(values.offset()) && mine.getRegionSize().equals(values.size()) && mine.hasOuterLayer(), "Validated mine options were rejected/changed by server");
        var before = mine.saveWithoutMetadata(level.registryAccess());
        // A bypassed client still cannot replace valid geometry with an invalid size.
        new MineGeneratorPacket("syncouterlayer", minePos, BlockPos.ZERO, new BlockPos(0, 5, 6), false).handle(() -> context(operator));
        h.assertValueEqual(mine.saveWithoutMetadata(level.registryAccess()), before, "Server accepted invalid geometry/shell toggle"); h.succeed();
    }
    @GameTest(templateNamespace="cplots", template="test_empty")
    public static void editorPreflightUsesActualDimensionHeightAndServerGeometryBounds(GameTestHelper h) {
        var level = h.getLevel(); BlockPos origin = h.absolutePos(new BlockPos(1, 2, 1));
        for (int y : new int[]{level.getMinBuildHeight() - origin.getY() - 1, level.getMaxBuildHeight() - origin.getY()}) {
            try {
                GeometryOptionsInput.parse(level, origin, new String[]{"0", Integer.toString(y), "0", "1", "1", "1"}, "0", false);
                throw new AssertionError("Out-of-height form was accepted");
            } catch (GeometryOptionsInput.Invalid invalid) {
                h.assertTrue(invalid.field() == GeometryOptionsInput.Field.OFFSET_Y, "Height error did not identify Y offset");
            }
        }
        var edge = GeometryOptionsInput.parse(level, origin, new String[]{"0", Integer.toString(level.getMaxBuildHeight() - origin.getY() - 1), "0", "1", "1", "1"}, "0", false);
        h.assertTrue(PacketAccess.validGeometry(level, origin, edge.offset(), edge.size()), "Editor/server height boundary disagrees");
        h.succeed();
    }
}
