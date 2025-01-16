package com.ashley.cplots.packet;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.registry.PacketRegistry;
import com.calemi.ccore.api.general.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public class MineGeneratorPacket {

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
        this.regionOffset = buf.readBlockPos();
        this.regionEdge = buf.readBlockPos();
        this.outerLayer = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(command, 20);
        buf.writeBlockPos(pos);
        buf.writeBlockPos(regionOffset);
        buf.writeBlockPos(regionEdge);
        buf.writeBoolean(outerLayer);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                Level level = player.level();
                if (level.getBlockEntity(pos) instanceof MineGeneratorBlockEntity mineGenerator) {
                    switch (command.toLowerCase()) {
                        case "syncregion" -> {
                            mineGenerator.setRegionOffset(new Location(level, regionOffset));
                            mineGenerator.setRegionSize(new Location(level, regionEdge));
                        }
                        case "syncouterlayer" -> mineGenerator.setHasOuterLayer(outerLayer);
                        default -> throw new IllegalArgumentException("Unknown command: " + command);
                    }
                    mineGenerator.markUpdated();

                    // Send updated data back to clients
                    PacketRegistry.CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() ->
                                    level.getChunkAt(pos)),
                            new MineGeneratorSyncPacket(pos, regionOffset, regionEdge, mineGenerator.hasOuterLayer()));
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }


}
