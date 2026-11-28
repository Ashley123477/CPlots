package com.ashley.cplots.packet;

import com.ashley.cplots.screen.GeometryOptionsInput;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MineGeometryPacketTest {
    private static final BlockPos ORIGIN = new BlockPos(-20_000_000, 64, -20_000_000);
    private static final BlockPos SIZE = new BlockPos(1, 2, 3);
    private static List<BlockPos> offsets() {
        return List.of(BlockPos.ZERO, new BlockPos(-12, 0, 3),
                new BlockPos(33_554_431, 2047, -33_554_432), new BlockPos(33_554_432, 2048, -33_554_433),
                new BlockPos(40_000_000, -3000, 40_000_000), new BlockPos(-40_000_000, 3000, -40_000_000),
                new BlockPos(Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE),
                new BlockPos(Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE));
    }
    @Test void requestsPreserveFullSignedOffsetsForBothCommands() {
        for (String command : List.of("syncregion", "syncouterlayer")) for (BlockPos offset : offsets()) {
            var wire = new FriendlyByteBuf(Unpooled.buffer()); var replay = new FriendlyByteBuf(Unpooled.buffer());
            try {
                new MineGeneratorPacket(command, ORIGIN, offset, SIZE, true).toBytes(wire);
                new MineGeneratorPacket(wire).toBytes(replay);
                assertFalse(wire.isReadable()); assertEquals(command, replay.readUtf(20));
                assertEquals(ORIGIN, replay.readBlockPos());
                assertEquals(offset, new BlockPos(replay.readInt(), replay.readInt(), replay.readInt()));
                assertEquals(SIZE, replay.readBlockPos()); assertTrue(replay.readBoolean()); assertFalse(replay.isReadable());
            } finally { wire.release(); replay.release(); }
        }
    }
    @Test void synchronizationPreservesFullSignedOffsets() {
        for (BlockPos offset : offsets()) for (boolean shell : new boolean[]{false, true}) {
            var wire = new FriendlyByteBuf(Unpooled.buffer()); var replay = new FriendlyByteBuf(Unpooled.buffer());
            try {
                new MineGeneratorSyncPacket(ORIGIN, offset, SIZE, shell).toBytes(wire);
                new MineGeneratorSyncPacket(wire).toBytes(replay);
                assertFalse(wire.isReadable()); assertEquals(ORIGIN, replay.readBlockPos());
                assertEquals(offset, new BlockPos(replay.readInt(), replay.readInt(), replay.readInt()));
                assertEquals(SIZE, replay.readBlockPos()); assertEquals(shell, replay.readBoolean()); assertFalse(replay.isReadable());
            } finally { wire.release(); replay.release(); }
        }
    }
    @Test void acceptedLongDistanceGeometryRetainsTheSameDestinationAfterEncoding() {
        var values = GeometryOptionsInput.parse(null, ORIGIN, new String[]{"40000000", "0", "40000000", "1", "2", "3"}, null, true);
        var wire = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new MineGeneratorPacket("syncregion", ORIGIN, values.offset(), values.size(), false).toBytes(wire);
            wire.readUtf(20); var origin = wire.readBlockPos();
            var offset = new BlockPos(wire.readInt(), wire.readInt(), wire.readInt());
            assertEquals(new BlockPos(20_000_000, 64, 20_000_000), origin.offset(offset));
            assertNull(PacketAccess.geometryError(null, origin, offset, wire.readBlockPos()));
        } finally { wire.release(); }
    }
    @Test void invalidOffsetCannotWrapToAnOtherwiseValidZeroOffset() {
        var wire = new FriendlyByteBuf(Unpooled.buffer()); var replay = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var origin = new BlockPos(0, 64, 0);
            new MineGeneratorPacket("syncregion", origin, new BlockPos(67_108_864, 0, 0), SIZE, false).toBytes(wire);
            new MineGeneratorPacket(wire).toBytes(replay); replay.readUtf(20); replay.readBlockPos();
            var offset = new BlockPos(replay.readInt(), replay.readInt(), replay.readInt());
            assertEquals(67_108_864, offset.getX());
            assertNotNull(PacketAccess.geometryError(null, origin, offset, replay.readBlockPos()));
        } finally { wire.release(); replay.release(); }
    }
}
