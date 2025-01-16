package com.ashley.cplots.packet;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.calemi.ccore.api.general.Location;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class MineGeneratorSyncPacket {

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
        this.regionOffset = buf.readBlockPos();
        this.regionSize = buf.readBlockPos();
        this.outerLayer = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBlockPos(regionOffset);
        buf.writeBlockPos(regionSize);
        buf.writeBoolean(outerLayer);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            Level level = Minecraft.getInstance().level;
            if (level != null && level.getBlockEntity(pos) instanceof MineGeneratorBlockEntity mineGenerator) {
                mineGenerator.setRegionOffset(new Location(level, regionOffset));
                mineGenerator.setRegionSize(new Location(level, regionSize));
                mineGenerator.setHasOuterLayer(outerLayer);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}

