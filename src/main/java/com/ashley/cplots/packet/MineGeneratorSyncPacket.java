package com.ashley.cplots.packet;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import com.ashley.cplots.packet.NetworkEvent;

import java.util.function.Supplier;

public class MineGeneratorSyncPacket implements PlotPayload {

    private final BlockPos pos;
    private final BlockPos regionOffset;
    private final BlockPos regionSize;
    private final boolean outerLayer;

    public MineGeneratorSyncPacket(BlockPos pos, BlockPos regionOffset, BlockPos regionSize, boolean outerLayer) {
        this.pos = pos;
        this.regionOffset = regionOffset;
        this.regionSize = regionSize;
        this.outerLayer = outerLayer;
    }

    public MineGeneratorSyncPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.regionOffset = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
        this.regionSize = buf.readBlockPos();
        this.outerLayer = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeInt(regionOffset.getX());
        buf.writeInt(regionOffset.getY());
        buf.writeInt(regionOffset.getZ());
        buf.writeBlockPos(regionSize);
        buf.writeBoolean(outerLayer);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> com.ashley.cplots.client.ClientPayloadHandlers.mine(pos, regionOffset, regionSize, outerLayer));
        ctx.get().setPacketHandled(true);
    }
}
