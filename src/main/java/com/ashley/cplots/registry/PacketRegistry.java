package com.ashley.cplots.registry;

import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.packet.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public class PacketRegistry {

    private static final String PROTOCOL_VERSION = "1";

    // Create a SimpleChannel instance for packet communication
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CPlotsRef.MOD_ID, "main_channel"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    /**
     * Registers all packets for the mod.
     */
    public static void registerPackets() {
        int id = 0;

        // Register packets with proper serialization and handling methods
        CHANNEL.registerMessage(id++, RentAcceptorPacket.class, RentAcceptorPacket::toBytes, RentAcceptorPacket::new, RentAcceptorPacket::handle);
        //CHANNEL.registerMessage(id++, ClientRentSyncPacket.class, ClientRentSyncPacket::toBytes, ClientRentSyncPacket::new, ClientRentSyncPacket::handle);
        CHANNEL.registerMessage(id++, MineGeneratorPacket.class, MineGeneratorPacket::toBytes, MineGeneratorPacket::new, MineGeneratorPacket::handle);
        CHANNEL.registerMessage(id++, MineGeneratorSyncPacket.class, MineGeneratorSyncPacket::toBytes, MineGeneratorSyncPacket::new, MineGeneratorSyncPacket::handle);
        CHANNEL.registerMessage(id++, CalculateRentAcceptorCountPacket.class, CalculateRentAcceptorCountPacket::toBytes, CalculateRentAcceptorCountPacket::new, CalculateRentAcceptorCountPacket::handle);
        CHANNEL.registerMessage(id++, CalculateRentAcceptorLimitPacket.class, CalculateRentAcceptorLimitPacket::toBytes, CalculateRentAcceptorLimitPacket::new, CalculateRentAcceptorLimitPacket::handle);
        CHANNEL.registerMessage(id++, RegionProtectorPacket.class, RegionProtectorPacket::toBytes, RegionProtectorPacket::new, RegionProtectorPacket::handle);
        CHANNEL.registerMessage(id++, ClientRentAcceptorWarningPacket.class, ClientRentAcceptorWarningPacket::toBytes, ClientRentAcceptorWarningPacket::new, ClientRentAcceptorWarningPacket::handle);
        CHANNEL.registerMessage(id++, SendClientCountPacket.class, SendClientCountPacket::toBytes, SendClientCountPacket::new, SendClientCountPacket::handle);
        CHANNEL.registerMessage(id++, SendClientLimitPacket.class, SendClientLimitPacket::toBytes, SendClientLimitPacket::new, SendClientLimitPacket::handle);


    }

    public static void sendToClient(Object msg, BlockPos pos) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), msg);
    }
}
