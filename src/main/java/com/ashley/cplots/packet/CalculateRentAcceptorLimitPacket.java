package com.ashley.cplots.packet;

import com.ashley.cplots.client.SafeClientSync;
import com.ashley.cplots.file.RentAcceptorTypesFile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.ashley.cplots.packet.NetworkEvent;

import java.util.function.Supplier;

public class CalculateRentAcceptorLimitPacket implements PlotPayload {

    private String type;

    public CalculateRentAcceptorLimitPacket() {}

    public CalculateRentAcceptorLimitPacket(String type) {
        this.type = type;
    }

    public CalculateRentAcceptorLimitPacket(FriendlyByteBuf buf) {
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
            int limit = RentAcceptorTypesFile.getLimit(type);
            SafeClientSync.sendClientLimit(player, limit);
        });

        context.setPacketHandled(true);
    }
}
