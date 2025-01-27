package com.ashley.cplots.packet;

import com.ashley.cplots.file.RentAcceptorTypesFile;
import com.ashley.cplots.packet.SendClientLimitPacket;
import com.ashley.cplots.registry.PacketRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CalculateRentAcceptorLimitPacket {

    private String type;

    public CalculateRentAcceptorLimitPacket() {}

    public CalculateRentAcceptorLimitPacket(String type) {
        this.type = type;
    }

    public CalculateRentAcceptorLimitPacket(FriendlyByteBuf buf) {
        type = buf.readUtf(50).trim();
    }

    public void toBytes (FriendlyByteBuf buf) {
        buf.writeUtf(type, 50);
    }

    public void handle (Supplier<NetworkEvent.Context> ctx) {

        ctx.get().enqueueWork(() -> {

            ServerPlayer player = ctx.get().getSender();

            if (player != null) {
                PacketRegistry.CHANNEL.sendTo(new SendClientLimitPacket(RentAcceptorTypesFile.getLimit(type)), ctx.get().getNetworkManager(), NetworkDirection.PLAY_TO_CLIENT);
            }
        });

        ctx.get().setPacketHandled(true);
    }
}