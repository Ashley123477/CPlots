package com.ashley.cplots.registry;

import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.packet.MineGeneratorPacket;
import com.ashley.cplots.packet.MineGeneratorSyncPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class PacketRegistry {

    private static final String PROTOCOL_VERSION = "1";

    // Create a SimpleChannel instance for packet communication
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CPlotsRef.MODID, "main_channel"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    /**
     * Registers all packets for the mod.
     */
    public static void registerPackets() {
        int id = 0;

        //CHANNEL.registerMessage(id++, PacketRegionProtector.class, PacketRegionProtector::toBytes, PacketRegionProtector::new, PacketRegionProtector::handle);
        //CHANNEL.registerMessage(id++, PacketRentAcceptor.class, PacketRentAcceptor::toBytes, PacketRentAcceptor::new, PacketRentAcceptor::handle);
        CHANNEL.registerMessage(id++, MineGeneratorPacket.class, MineGeneratorPacket::toBytes, MineGeneratorPacket::new, MineGeneratorPacket::handle);
        CHANNEL.registerMessage(id++, MineGeneratorSyncPacket.class, MineGeneratorSyncPacket::toBytes, MineGeneratorSyncPacket::new, MineGeneratorSyncPacket::handle);

    }
}
