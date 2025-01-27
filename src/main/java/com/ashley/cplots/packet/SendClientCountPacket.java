package com.ashley.cplots.packet;

import com.ashley.cplots.screen.RentAcceptorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SendClientCountPacket {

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

        ctx.get().enqueueWork(() -> {

            if (Minecraft.getInstance().screen instanceof RentAcceptorScreen screenRentAcceptor) {
                screenRentAcceptor.typeCount = count;
            }
        });

        ctx.get().setPacketHandled(true);
    }
}