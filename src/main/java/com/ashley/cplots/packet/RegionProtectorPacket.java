package com.ashley.cplots.packet;

import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.helper.LogHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.ashley.cplots.packet.NetworkEvent;

import java.util.function.Supplier;

public class RegionProtectorPacket implements PlotPayload {

    private String command;
    private BlockPos pos;
    private BlockPos regionOffset;
    private BlockPos regionEdge;
    private int priority;
    private boolean global;
    private int regionTypeIndex;
    private int ruleSetIndex;
    private byte ruleOverrideIndex;
    private String plotName;

    public RegionProtectorPacket() {}

    public RegionProtectorPacket(String command, BlockPos pos, BlockPos regionOffset, BlockPos regionEdge, int priority, boolean global, int regionTypeIndex, int ruleSetIndex, byte ruleOverrideIndex, String plotName) {
        this.command = command;
        this.pos = pos;
        this.regionOffset = regionOffset;
        this.regionEdge = regionEdge;
        this.priority = priority;
        this.global = global;
        this.regionTypeIndex = regionTypeIndex;
        this.ruleSetIndex = ruleSetIndex;
        this.ruleOverrideIndex = ruleOverrideIndex;
        this.plotName = plotName;
    }

    public RegionProtectorPacket(String command, BlockPos pos, BlockPos regionOffset, BlockPos regionEdge) {
        this(command, pos, regionOffset, regionEdge, 0, false, 0, 0, (byte) 0, "");
    }

    public RegionProtectorPacket(String command, BlockPos pos, int priority) {
        this(command, pos, BlockPos.ZERO, BlockPos.ZERO, priority, false, 0, 0, (byte) 0, "");
    }

    public RegionProtectorPacket(String command, BlockPos pos, boolean global, int regionTypeIndex) {
        this(command, pos, BlockPos.ZERO, BlockPos.ZERO, 0, global, regionTypeIndex, 0, (byte) 0, "");
    }

    public RegionProtectorPacket(String command, BlockPos pos, int ruleSetIndex, byte ruleOverrideIndex) {
        this(command, pos, BlockPos.ZERO, BlockPos.ZERO, 0, false, 0, ruleSetIndex, ruleOverrideIndex, "");
    }

    public RegionProtectorPacket(String command, BlockPos pos) {
        this(command, pos, BlockPos.ZERO, BlockPos.ZERO, 0, false, 0, 0, (byte) 0, "");
    }

    public RegionProtectorPacket(String command, BlockPos pos, String plotName) {
        this(command, pos, BlockPos.ZERO, BlockPos.ZERO, 0, false, 0, 0, (byte) 0, plotName);
    }

    public RegionProtectorPacket(FriendlyByteBuf buf) {
        command = buf.readUtf(14).trim();
        pos = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
        regionOffset = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
        regionEdge = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
        priority = buf.readInt();
        global = buf.readBoolean();
        regionTypeIndex = buf.readInt();
        ruleSetIndex = buf.readInt();
        ruleOverrideIndex = buf.readByte();
        plotName = buf.readUtf(100).trim();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(command, 14);
        buf.writeInt(pos.getX());
        buf.writeInt(pos.getY());
        buf.writeInt(pos.getZ());
        buf.writeInt(regionOffset.getX());
        buf.writeInt(regionOffset.getY());
        buf.writeInt(regionOffset.getZ());
        buf.writeInt(regionEdge.getX());
        buf.writeInt(regionEdge.getY());
        buf.writeInt(regionEdge.getZ());
        buf.writeInt(priority);
        buf.writeBoolean(global);
        buf.writeInt(regionTypeIndex);
        buf.writeInt(ruleSetIndex);
        buf.writeByte(ruleOverrideIndex);
        buf.writeUtf(plotName, 100);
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
            if (!java.util.Set.of("synclocations","syncpriority","syncglobal","syncregiontype","syncrule","saveplot","loadplot").contains(command.toLowerCase(java.util.Locale.ROOT))) return;
            if (command.equalsIgnoreCase("synclocations") && !PacketAccess.validGeometry(player,pos,regionOffset,regionEdge)) return;
            if (command.equalsIgnoreCase("syncregiontype") && (regionTypeIndex < 0 || regionTypeIndex > 2)) return;
            if (command.equalsIgnoreCase("syncpriority") && (priority < -1_000_000 || priority > 1_000_000)) return;
            if (command.equalsIgnoreCase("syncrule") && !PacketAccess.validRule(ruleSetIndex, ruleOverrideIndex)) return;
            Location location = new Location(player.level(), pos);

            if (location.getBlockEntity() instanceof RegionProtectorBlockEntity regionProtector) {
                switch (command.toLowerCase(java.util.Locale.ROOT)) {
                    case "synclocations" -> {
                        regionProtector.profile.setOffset(new Location(player.level(), regionOffset));
                        regionProtector.profile.setSize(new Location(player.level(), regionEdge));
                    }
                    case "syncpriority" -> regionProtector.profile.setPriority(priority);
                    case "syncglobal" -> {
                        regionProtector.profile.setGlobal(global);
                        LogHelper.log(CPlotsRef.MODNAME, "Global set to: " + global);
                    }
                    case "syncregiontype" -> regionProtector.profile.setType(RegionProfile.Type.fromIndex(regionTypeIndex));
                    case "syncrule" -> regionProtector.profile.getRuleSet().ruleSets[ruleSetIndex] = RegionRuleSet.RuleOverrideType.fromIndex(ruleOverrideIndex);
                    case "saveplot" -> regionProtector.savePlot(player);
                    case "loadplot" -> regionProtector.loadPlot((ServerLevel) player.level(), player);
                    default -> LogHelper.log(CPlotsRef.MODNAME, "Unknown command: " + command);
                }

                regionProtector.markUpdated();
            }
        });

        context.setPacketHandled(true);
    }
}
