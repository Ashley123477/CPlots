package com.ashley.cplots.plots;

import com.ashley.cplots.api.util.helper.PlotKey;
import com.ashley.cplots.packet.RentAcceptorPacket;
import com.google.gson.Gson;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PlotKeyContractTest {
    @TempDir Path directory;
    private static final String HEADER="plotName,rentType,rentTimeHours,rentCost,autoReset,resetTimeSeconds\n";
    private static List<String> keys() {
        return List.of("x".repeat(64),"x".repeat(65),"x".repeat(100),"界".repeat(100),"😀".repeat(50));
    }
    @Test void definitionsAndWireRoundTripSupportedKeysWithoutPrefixes() {
        for(String key:keys()) {
            var rows=PlotDocument.csv(HEADER+key+",Residential,1,1,false,60\n");
            assertTrue(PlotDefinitionStore.candidate(rows,Set.of("Residential")).containsKey(key));
            String json=new Gson().toJson(Map.of(key,Map.of("rentType","Residential","rentTimeHours",1,"rentCost",1,"autoReset",false,"resetTimeSeconds",60)));
            assertEquals(key,PlotDocument.local(json).getFirst().plotName());
            assertEquals(key,roundTrip(key));
        }
        assertEquals("",roundTrip(""));
    }
    @Test void invalidReferencesAreRejectedWithoutNormalizingToAnExistingKey() {
        for(String invalid:new String[]{"", " ", " room", "room ","x".repeat(101),null}) assertFalse(PlotKey.valid(invalid));
        assertTrue(PlotKey.validReference("")); assertFalse(PlotKey.validReference(null));
        assertEquals("room ",roundTrip("room ")); // Handler rejects it; the decoder must never turn it into "room".
    }
    @Test void oversizedKeysAreRejectedByDefinitionsEncoderAndDecoder() {
        String key="x".repeat(PlotKey.MAX_LENGTH+1);
        assertThrows(IllegalArgumentException.class,()->PlotDocument.csv(HEADER+key+",Residential,1,1,false,0\n"));
        assertThrows(IllegalArgumentException.class,()->PlotDefinitionStore.candidate(List.of(new PlotRow(key,"Residential",1,1,false,0)),Set.of("Residential")));
        var encoded=new FriendlyByteBuf(Unpooled.buffer());
        try {
            assertThrows(EncoderException.class,()->new RentAcceptorPacket("syncoptions",BlockPos.ZERO,1,1,"Residential",key,0).toBytes(encoded));
            encoded.clear(); encoded.writeUtf("syncoptions"); encoded.writeInt(0); encoded.writeInt(0); encoded.writeInt(0);
            encoded.writeFloat(1); encoded.writeLong(1); encoded.writeUtf("Residential"); encoded.writeUtf(key);
            assertThrows(DecoderException.class,()->new RentAcceptorPacket(encoded));
        } finally { encoded.release(); }
    }
    @Test void rejectingLongDefinitionKeysPreservesPublishedDefinitionsAndCache() throws Exception {
        var store=new PlotDefinitionStore(directory.resolve("cache.json"));
        var initial=store.prepare(PlotDocument.csv(HEADER+"room,Residential,1,100,false,60\n"),Set.of("Residential"));
        store.publish(initial); byte[] before=Files.readAllBytes(directory.resolve("cache.json"));
        assertThrows(IllegalArgumentException.class,()->store.prepare(List.of(new PlotRow("x".repeat(101),"Residential",1,1,false,0)),Set.of("Residential")));
        assertSame(initial,store.active()); assertArrayEquals(before,Files.readAllBytes(directory.resolve("cache.json")));
    }
    private static String roundTrip(String key) {
        var buffer=new FriendlyByteBuf(Unpooled.buffer()); var replay=new FriendlyByteBuf(Unpooled.buffer());
        try {
            new RentAcceptorPacket("syncoptions",BlockPos.ZERO,1,1,"Residential",key,60).toBytes(buffer);
            new RentAcceptorPacket(buffer).toBytes(replay);
            replay.readUtf(100); replay.skipBytes(12+4+8); replay.readUtf(100);
            return replay.readUtf(PlotKey.MAX_LENGTH);
        } finally { buffer.release(); replay.release(); }
    }
}
