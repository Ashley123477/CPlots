package com.ashley.cplots.registry;

import com.ashley.cplots.packet.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.HashMap;
import java.util.Map;
import java.util.function.*;

public final class PacketRegistry {
    private static final Map<Class<?>, CustomPacketPayload.Type<?>> TYPES = new HashMap<>();
    public static final Channel CHANNEL = new Channel();

    public static void registerPackets(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        server(registrar, "rent_acceptor", RentAcceptorPacket.class, RentAcceptorPacket::new, RentAcceptorPacket::toBytes, RentAcceptorPacket::handle);
        server(registrar, "mine_generator", MineGeneratorPacket.class, MineGeneratorPacket::new, MineGeneratorPacket::toBytes, MineGeneratorPacket::handle);
        server(registrar, "region_protector", RegionProtectorPacket.class, RegionProtectorPacket::new, RegionProtectorPacket::toBytes, RegionProtectorPacket::handle);
        server(registrar, "calculate_count", CalculateRentAcceptorCountPacket.class, CalculateRentAcceptorCountPacket::new, CalculateRentAcceptorCountPacket::toBytes, CalculateRentAcceptorCountPacket::handle);
        server(registrar, "calculate_limit", CalculateRentAcceptorLimitPacket.class, CalculateRentAcceptorLimitPacket::new, CalculateRentAcceptorLimitPacket::toBytes, CalculateRentAcceptorLimitPacket::handle);
        client(registrar, "mine_sync", MineGeneratorSyncPacket.class, MineGeneratorSyncPacket::new, MineGeneratorSyncPacket::toBytes, MineGeneratorSyncPacket::handle);
        client(registrar, "rent_warning", ClientRentAcceptorWarningPacket.class, ClientRentAcceptorWarningPacket::new, ClientRentAcceptorWarningPacket::toBytes, ClientRentAcceptorWarningPacket::handle);
        client(registrar, "rent_count", SendClientCountPacket.class, SendClientCountPacket::new, SendClientCountPacket::toBytes, SendClientCountPacket::handle);
        client(registrar, "rent_limit", SendClientLimitPacket.class, SendClientLimitPacket::new, SendClientLimitPacket::toBytes, SendClientLimitPacket::handle);
    }
    private static <T extends PlotPayload> CustomPacketPayload.Type<T> remember(String name, Class<T> clazz) {
        var type = new CustomPacketPayload.Type<T>(ResourceLocation.fromNamespaceAndPath("cplots", name));
        TYPES.put(clazz, type);
        return type;
    }
    private static <T extends PlotPayload> void server(PayloadRegistrar registrar, String name, Class<T> clazz,
            Function<FriendlyByteBuf,T> decoder, BiConsumer<T,FriendlyByteBuf> encoder, BiConsumer<T,Supplier<NetworkEvent.Context>> handler) {
        registrar.playToServer(remember(name, clazz), StreamCodec.of((buf, packet) -> encoder.accept(packet, buf), decoder::apply),
                (packet, context) -> handler.accept(packet, () -> new NetworkEvent.Context(context)));
    }
    private static <T extends PlotPayload> void client(PayloadRegistrar registrar, String name, Class<T> clazz,
            Function<FriendlyByteBuf,T> decoder, BiConsumer<T,FriendlyByteBuf> encoder, BiConsumer<T,Supplier<NetworkEvent.Context>> handler) {
        registrar.playToClient(remember(name, clazz), StreamCodec.of((buf, packet) -> encoder.accept(packet, buf), decoder::apply),
                (packet, context) -> handler.accept(packet, () -> new NetworkEvent.Context(context)));
    }
    public static CustomPacketPayload.Type<?> typeFor(Class<?> clazz) {
        var type = TYPES.get(clazz);
        if (type == null) throw new IllegalStateException("Unregistered CPlots payload: " + clazz.getName());
        return type;
    }
    public static final class Channel {
        public void sendToServer(PlotPayload payload) { PacketDistributor.sendToServer(payload); }
    }
}
