package com.ashley.cplots.packet;
import com.ashley.cplots.registry.PacketRegistry;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
public interface PlotPayload extends CustomPacketPayload {
    @Override
    default Type<? extends CustomPacketPayload> type() { return PacketRegistry.typeFor(getClass()); }
}
