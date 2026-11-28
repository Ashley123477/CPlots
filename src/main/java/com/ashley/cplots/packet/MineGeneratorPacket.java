package com.ashley.cplots.packet;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.client.SafeClientSync;
import com.ashley.cplots.registry.PacketRegistry;
import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import com.ashley.cplots.packet.NetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.Supplier;

public class MineGeneratorPacket implements PlotPayload {

    private final String command;
    private final BlockPos pos;
    private final BlockPos regionOffset;
    private final BlockPos regionEdge;
    private final boolean outerLayer;

    public MineGeneratorPacket(String command, BlockPos pos, BlockPos regionOffset, BlockPos regionEdge, boolean outerLayer) {
        this.command = command;
        this.pos = pos;
        this.regionOffset = regionOffset;
        this.regionEdge = regionEdge;
        this.outerLayer = outerLayer;
    }

    public MineGeneratorPacket(FriendlyByteBuf buf) {
        this.command = buf.readUtf(20).trim();
        this.pos = buf.readBlockPos();
        this.regionOffset = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
        this.regionEdge = buf.readBlockPos();
        this.outerLayer = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(command, 20);
        buf.writeBlockPos(pos);
        // Relative offsets can exceed BlockPos's packed coordinate range even inside world bounds.
        buf.writeInt(regionOffset.getX());
        buf.writeInt(regionOffset.getY());
        buf.writeInt(regionOffset.getZ());
        buf.writeBlockPos(regionEdge);
        buf.writeBoolean(outerLayer);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();

        if (player == null) {
            context.setPacketHandled(true);
            return;
        }

        context.enqueueWork(() -> {
            if (!PacketAccess.administrator(player, pos)) return;
            if (!java.util.Set.of("syncregion","syncouterlayer").contains(command.toLowerCase(java.util.Locale.ROOT))) return;
            if (!PacketAccess.validOperationRegion(regionEdge) || !PacketAccess.validGeometry(player,pos,regionOffset,regionEdge)) return;
            Level level = player.level();

            if (level.getBlockEntity(pos) instanceof MineGeneratorBlockEntity mineGenerator) {

                if (!mineGenerator.setGeometry(regionOffset, regionEdge, outerLayer)) return;

                // Send updated data back to clients safely
                if (level instanceof ServerLevel serverLevel) {
                    SafeClientSync.syncMineGenerator(serverLevel, pos, mineGenerator.getRegionOffset(), mineGenerator.getRegionSize(), mineGenerator.hasOuterLayer());
                }
            }
        });

        context.setPacketHandled(true);
    }
}

