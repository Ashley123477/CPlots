package com.ashley.cplots.packet;

import net.minecraft.network.FriendlyByteBuf;
import com.ashley.cplots.packet.NetworkEvent;

import java.util.function.Supplier;

public class SendClientCountPacket implements PlotPayload {

    private int count;

    public SendClientCountPacket() {}

    public SendClientCountPacket(int count) {
        this.count = count;
    }

    public SendClientCountPacket(FriendlyByteBuf buf) {
        count = buf.readInt();
    }

    public void toBytes (FriendlyByteBuf buf) {
        buf.writeInt(count);
    }

    public void handle (Supplier<NetworkEvent.Context> ctx) {

        ctx.get().enqueueWork(() -> com.ashley.cplots.client.ClientPayloadHandlers.count(count));
        ctx.get().setPacketHandled(true);
    }
}
