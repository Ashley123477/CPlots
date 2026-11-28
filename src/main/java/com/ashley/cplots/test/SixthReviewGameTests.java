package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.PlotsFile;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@GameTestHolder("cplots_sixth_review") @PrefixGameTestTemplate(false)
public final class SixthReviewGameTests {
    private static final class Operator extends ServerPlayer {
        Operator(ServerLevel level,BlockPos pos) {
            super(level.getServer(),level,new GameProfile(UUID.randomUUID(),"key_operator"),ClientInformation.createDefault());
            setPos(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
        }
        @Override public boolean isCreative() { return true; }
        @Override public boolean hasPermissions(int permission) { return true; }
        @Override public void sendSystemMessage(Component message) {}
    }
    private static RentAcceptorBlockEntity rent(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(1,2,1)); h.getLevel().setBlockAndUpdate(pos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent=(RentAcceptorBlockEntity)h.getLevel().getBlockEntity(pos); rent.onLoad(); rent.rentType="Residential"; rent.markUpdated(); return rent;
    }
    private static void send(Operator operator,RentAcceptorPacket packet,boolean roundTrip) {
        if(roundTrip) {
            var buffer=new FriendlyByteBuf(Unpooled.buffer());
            try { packet.toBytes(buffer); packet=new RentAcceptorPacket(buffer); } finally { buffer.release(); }
        }
        var context=(IPayloadContext)Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),new Class<?>[]{IPayloadContext.class},(proxy,method,args)->{
            if(method.getName().equals("player")) return operator;
            if(method.getName().equals("enqueueWork")) { ((Runnable)args[0]).run(); return CompletableFuture.completedFuture(null); }
            throw new UnsupportedOperationException(method.getName());
        });
        packet.handle(()->new NetworkEvent.Context(context));
    }
    @GameTest(templateNamespace="cplots_sixth_review",template="test_empty")
    public static void keyPacketsKeepFullReferencesAndRejectInvalidOptions(GameTestHelper h) {
        var rent=rent(h); var operator=new Operator(h.getLevel(),rent.getBlockPos());
        var previous=PlotsFile.list;
        try {
            String prefix="x".repeat(64);
            var definitions=new LinkedHashMap<String,PlotsFile.PlotEntry>();
            for(String key:List.of(prefix,prefix+"y","x".repeat(100),"界".repeat(100),"😀".repeat(50)))
                definitions.put(key,new PlotsFile.PlotEntry("Residential",1,100,false,60));
            PlotsFile.list=Map.copyOf(definitions);
            for(String key:definitions.keySet()) {
                send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),2,321,"Residential",key,60),true);
                h.assertTrue(key.equals(rent.fileKey),"Key was truncated or selected a matching prefix");
            }
            var before=rent.saveWithoutMetadata(h.getLevel().registryAccess());
            for(String invalid:List.of(prefix+" "," "+prefix,"x".repeat(101),"missing")) {
                send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),3,0,"Residential",invalid,0),false);
                h.assertValueEqual(rent.saveWithoutMetadata(h.getLevel().registryAccess()),before,"Invalid key changed existing settings");
            }
            for(float invalid:new float[]{0,-1,Float.NaN,Float.POSITIVE_INFINITY,1_000_000}) {
                send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),invalid,0,"Residential",prefix,0),true);
                h.assertValueEqual(rent.saveWithoutMetadata(h.getLevel().registryAccess()),before,"Invalid hours changed settings");
            }
            send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),1,-1,"Residential",prefix,0),true);
            h.assertValueEqual(rent.saveWithoutMetadata(h.getLevel().registryAccess()),before,"Negative price changed settings");
            send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),1,0,"Residential",prefix,-1),true);
            h.assertValueEqual(rent.saveWithoutMetadata(h.getLevel().registryAccess()),before,"Negative delay changed settings");
            send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),1,0,"Residential","",0),true);
            h.assertTrue(rent.fileKey.isEmpty() && rent.costToFillRentTime==0 && rent.plotResetTimeSeconds==0,"Intentional free/manual settings were rejected");
            h.succeed();
        } finally { PlotsFile.list=previous; }
    }
    @GameTest(templateNamespace="cplots_sixth_review",template="test_empty")
    public static void oversizedLegacyKeySurvivesNativeNbtAndLedgerViewsUntilExplicitRepair(GameTestHelper h) {
        var rent=rent(h); String legacy="legacy_"+"x".repeat(140); rent.fileKey=legacy;
        var team=RegionTeam.create("legacy_key_"+UUID.randomUUID(),h.makeMockPlayer(GameType.SURVIVAL),null);
        rent.maxRentHours=8; rent.costToFillRentTime=321; rent.refillRentTime(); rent.setResidentTeam(team);
        long expiry=rent.rentExpirySeconds; var nativeTag=rent.saveWithoutMetadata(h.getLevel().registryAccess());
        var loaded=new RentAcceptorBlockEntity(rent.getBlockPos(),rent.getBlockState()); loaded.setLevel(h.getLevel());
        loaded.loadWithComponents(nativeTag,h.getLevel().registryAccess());
        h.assertTrue(legacy.equals(loaded.fileKey),"Native NBT truncated a saved oversized key");
        PersistentPlots.loadRent(loaded);
        h.assertTrue(legacy.equals(loaded.fileKey) && loaded.rentExpirySeconds==expiry,"Ledger view changed a saved oversized key or paid deadline");
        var json=new com.google.gson.Gson(); var ledger=json.fromJson(json.toJson(PersistentPlots.ledger()),PlotLedger.class);
        h.assertTrue(legacy.equals(ledger.leases.get(PersistentPlots.key(h.getLevel(),rent.getBlockPos())).fileKey),"Ledger serialization truncated legacy key");
        var operator=new Operator(h.getLevel(),rent.getBlockPos());
        send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),1,0,"Residential",legacy,0),false);
        h.assertTrue(legacy.equals(rent.fileKey) && rent.rentExpirySeconds==expiry && rent.costToFillRentTime==321,"Invalid legacy edit mutated occupancy");
        send(operator,new RentAcceptorPacket("syncoptions",rent.getBlockPos(),8,321,"Residential","",60),true);
        h.assertTrue(rent.fileKey.isEmpty() && rent.rentExpirySeconds==expiry && rent.residentTeamID.equals(team.getId()),"Explicit key repair changed paid occupancy");
        rent.emptyRentTime(); team.delete(); h.succeed();
    }
}
