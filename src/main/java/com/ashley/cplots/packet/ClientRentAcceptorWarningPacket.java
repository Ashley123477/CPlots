package com.ashley.cplots.packet;

import com.ashley.cplots.registry.PacketRegistry;
import com.ashley.cplots.screen.RentAcceptorScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public class ClientRentAcceptorWarningPacket {

    private final String warningMessage;

    // Constructor
    public ClientRentAcceptorWarningPacket(String warningMessage) {
        this.warningMessage = warningMessage;
    }

    // Constructor to decode from buffer
    public ClientRentAcceptorWarningPacket(FriendlyByteBuf buf) {
        this.warningMessage = buf.readUtf(256); // Read the message from the buffer
    }

    // Encode to buffer
    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(this.warningMessage); // Write the message to the buffer
    }

    // Handle the packet on the client
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            if (net.minecraft.client.Minecraft.getInstance().screen instanceof RentAcceptorScreen rentAcceptorScreen) {
                rentAcceptorScreen.setWarningMessage(warningMessage);
            }
        });
        ctx.get().setPacketHandled(true);
    }

    // Utility method to send this packet
    public static void send(ServerPlayer player, String message) {
        PacketRegistry.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ClientRentAcceptorWarningPacket(message));
    }
}
