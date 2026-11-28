package com.ashley.cplots.plots;

import com.ashley.cplots.api.util.helper.RentType;
import com.ashley.cplots.packet.*;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class RentTypeContractTest {
    @Test void queryPacketsRoundTripAllSupportedLengthsIncludingUnicode() {
        for (int length : new int[]{50,51,64,100}) for (String type : new String[]{"x".repeat(length), "界".repeat(length)}) {
            var count = new FriendlyByteBuf(Unpooled.buffer());
            var limit = new FriendlyByteBuf(Unpooled.buffer());
            var replay = new FriendlyByteBuf(Unpooled.buffer());
            try {
                new CalculateRentAcceptorCountPacket(type).toBytes(count);
                new CalculateRentAcceptorLimitPacket(type).toBytes(limit);
                new CalculateRentAcceptorCountPacket(count).toBytes(replay);
                assertEquals(type, replay.readUtf(RentType.MAX_LENGTH));
                replay.clear();
                new CalculateRentAcceptorLimitPacket(limit).toBytes(replay);
                assertEquals(type, replay.readUtf(RentType.MAX_LENGTH));
            } finally { count.release(); limit.release(); replay.release(); }
        }
    }
    @Test void optionPacketSharesTheSameBoundary() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        var replay = new FriendlyByteBuf(Unpooled.buffer());
        String type = "x".repeat(RentType.MAX_LENGTH);
        try {
            new RentAcceptorPacket("syncoptions", BlockPos.ZERO, 1, 1, type, "", 1).toBytes(buffer);
            new RentAcceptorPacket(buffer).toBytes(replay);
            assertEquals("syncoptions", replay.readUtf(100));
            replay.skipBytes(12 + 4 + 8);
            assertEquals(type, replay.readUtf(RentType.MAX_LENGTH));
        } finally { buffer.release(); replay.release(); }
    }
    @Test void oversizedQueryIsRejectedByBothEncoderAndDecoder() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        String oversized = "x".repeat(RentType.MAX_LENGTH + 1);
        try {
            assertThrows(EncoderException.class, () -> new CalculateRentAcceptorCountPacket(oversized).toBytes(buffer));
            assertThrows(EncoderException.class, () -> new CalculateRentAcceptorLimitPacket(oversized).toBytes(buffer));
            buffer.clear(); buffer.writeUtf(oversized);
            assertThrows(DecoderException.class, () -> new CalculateRentAcceptorCountPacket(buffer));
            buffer.readerIndex(0);
            assertThrows(DecoderException.class, () -> new CalculateRentAcceptorLimitPacket(buffer));
        } finally { buffer.release(); }
    }
    @Test void definitionsAndConfiguredTypesUseTheSameContract() {
        String header = "plotName,rentType,rentTimeHours,rentCost,autoReset,resetTimeSeconds\n";
        String valid = "x".repeat(RentType.MAX_LENGTH);
        var rows = PlotDocument.csv(header + "room," + valid + ",1,1,false,0\n");
        assertEquals(valid, PlotDefinitionStore.candidate(rows, Set.of(valid)).get("room").getRentType());
        assertThrows(IllegalArgumentException.class, () -> PlotDocument.csv(header + "room," + valid + "x,1,1,false,0\n"));
        assertThrows(IllegalArgumentException.class, () -> PlotDefinitionStore.candidate(rows, Set.of(valid, valid + "x")));
        for (String invalid : new String[]{"", " ", " Residential", "Residential ", valid + "x"}) assertFalse(RentType.valid(invalid));
        assertFalse(RentType.valid(null));
    }
}
