package com.ashley.cplots.packet;

import net.minecraft.network.FriendlyByteBuf;
import com.ashley.cplots.packet.NetworkEvent;

import java.util.function.Supplier;

public class SendClientLimitPacket implements PlotPayload {

    private int count;

    public SendClientLimitPacket() {}

    public SendClientLimitPacket(int count) {
        this.count = count;
    }

    public SendClientLimitPacket(FriendlyByteBuf buf) {
        count = buf.readInt();
    }

    public void toBytes (FriendlyByteBuf buf) {
        buf.writeInt(count);
    }

    public void handle (Supplier<NetworkEvent.Context> ctx) {

        ctx.get().enqueueWork(() -> com.ashley.cplots.client.ClientPayloadHandlers.limit(count));
        ctx.get().setPacketHandled(true);
    }
}
