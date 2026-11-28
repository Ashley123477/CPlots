package com.ashley.cplots.client;

import com.ashley.cplots.packet.ClientRentAcceptorWarningPacket;
import com.ashley.cplots.registry.PacketRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public class SafeClientMessage {
    public static void send(ServerPlayer player, String message) {
        if (player.level().isClientSide) return; // Shouldn't happen, but better safe than sorry

        if (player.connection != null) {
            PacketDistributor.sendToPlayer(player, new ClientRentAcceptorWarningPacket(message));
        }
    }
}
