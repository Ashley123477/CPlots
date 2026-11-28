package com.ashley.cplots.client;

import com.ashley.cplots.packet.MineGeneratorSyncPacket;
import com.ashley.cplots.packet.SendClientCountPacket;
import com.ashley.cplots.packet.SendClientLimitPacket;
import com.ashley.cplots.registry.PacketRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.PacketDistributor;

public class SafeClientSync {
    public static void syncMineGenerator(ServerLevel level, BlockPos pos, BlockPos offset, BlockPos size, boolean outerLayer) {
        // Avoid referencing client-only classes here!
        LevelChunk chunk = level.getChunkAt(pos);
        PacketDistributor.sendToPlayersTrackingChunk(level, chunk.getPos(),
                new MineGeneratorSyncPacket(pos, offset, size, outerLayer)
        );
    }

    public static void sendClientCount(ServerPlayer player, int count) {
        PacketDistributor.sendToPlayer(player, new SendClientCountPacket(count));
    }

    public static void sendClientLimit(ServerPlayer player, int limit) {
        PacketDistributor.sendToPlayer(player, new SendClientLimitPacket(limit));
    }
}
