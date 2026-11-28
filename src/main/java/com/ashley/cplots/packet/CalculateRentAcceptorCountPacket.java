package com.ashley.cplots.packet;

import com.ashley.cplots.api.util.helper.RentAcceptorTypeHelper;
import com.ashley.cplots.client.SafeClientSync;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.ashley.cplots.packet.NetworkEvent;

import java.util.function.Supplier;

public class CalculateRentAcceptorCountPacket implements PlotPayload {

    private String type;

    public CalculateRentAcceptorCountPacket() {}

    public CalculateRentAcceptorCountPacket(String type) {
        this.type = type;
    }

    public CalculateRentAcceptorCountPacket(FriendlyByteBuf buf) {
        this.type = buf.readUtf(com.ashley.cplots.api.util.helper.RentType.MAX_LENGTH).trim();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(type, com.ashley.cplots.api.util.helper.RentType.MAX_LENGTH);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();

        if (player == null) {
            context.setPacketHandled(true);
            return;
        }

        context.enqueueWork(() -> {
            int count = RentAcceptorTypeHelper.calculateRentTypeCount(player, type);
            SafeClientSync.sendClientCount(player, count);
        });

        context.setPacketHandled(true);
    }
}
