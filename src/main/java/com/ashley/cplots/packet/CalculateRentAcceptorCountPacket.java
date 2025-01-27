package com.ashley.cplots.packet;

import com.ashley.cplots.api.util.helper.RentAcceptorTypeHelper;
import com.ashley.cplots.registry.PacketRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CalculateRentAcceptorCountPacket {

    private String type;

    public CalculateRentAcceptorCountPacket() {}

    public CalculateRentAcceptorCountPacket(String type) {
        this.type = type;
    }

    public CalculateRentAcceptorCountPacket(FriendlyByteBuf buf) {
        type = buf.readUtf(50).trim();
    }

    public void toBytes (FriendlyByteBuf buf) {
        buf.writeUtf(type, 50);
    }

    public void handle (Supplier<NetworkEvent.Context> ctx) {

        ctx.get().enqueueWork(() -> {

            ServerPlayer player = ctx.get().getSender();

            if (player != null) {

                PacketRegistry.CHANNEL.sendTo(new SendClientCountPacket(RentAcceptorTypeHelper.calculateRentTypeCount(player, type)), ctx.get().getNetworkManager(), NetworkDirection.PLAY_TO_CLIENT);
            }
        });

        ctx.get().setPacketHandled(true);
    }
}