package com.ashley.cplots.packet;

import com.ashley.cplots.screen.RentAcceptorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SendClientLimitPacket {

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

        ctx.get().enqueueWork(() -> {

            if (Minecraft.getInstance().screen instanceof RentAcceptorScreen screenRentAcceptor) {
                screenRentAcceptor.typeLimit = count;
            }
        });

        ctx.get().setPacketHandled(true);
    }
}