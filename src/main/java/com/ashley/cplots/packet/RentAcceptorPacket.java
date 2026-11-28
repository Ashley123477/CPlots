package com.ashley.cplots.packet;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.api.util.helper.RentAcceptorTypeHelper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.client.SafeClientMessage;
import com.ashley.cplots.file.RentAcceptorTypesFile;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.ashley.cplots.packet.NetworkEvent;

import java.util.function.Supplier;

import static com.ashley.cplots.api.util.helper.TeamHelper.isFTBTeamsLoaded;

public class RentAcceptorPacket implements PlotPayload {

    private String command;
    private BlockPos pos;
    private float maxRentTicks;
    private long costToFill;
    private String type;
    private String fileKey;
    private int ruleSetIndex;
    private byte ruleOverrideIndex;
    private boolean autoResetPlot;
    private int plotResetTimeSeconds;

    public RentAcceptorPacket() {}

    public RentAcceptorPacket(String command, BlockPos pos, float maxRentTicks, long costToFill, String type, String fileKey, int ruleSetIndex, byte ruleOverrideIndex, boolean shouldResetPlot, int plotResetTimeSeconds) {
        this.command = command;
        this.pos = pos;
        this.maxRentTicks = maxRentTicks;
        this.costToFill = costToFill;
        this.type = type;
        this.fileKey = fileKey;
        this.ruleSetIndex = ruleSetIndex;
        this.ruleOverrideIndex = ruleOverrideIndex;
        this.autoResetPlot = shouldResetPlot;
        this.plotResetTimeSeconds = plotResetTimeSeconds;
    }

    public RentAcceptorPacket(String command, BlockPos pos, int ruleSetIndex, byte ruleOverrideIndex) {
        this(command, pos, 0, 0, "", "", ruleSetIndex, ruleOverrideIndex, false, 0);
    }

    public RentAcceptorPacket(String command, BlockPos pos, float maxRentTicks, long costToFill, String type, String fileKey, int plotResetTimeSeconds) {
        this(command, pos, maxRentTicks, costToFill, type, fileKey, 0, (byte)0, false, plotResetTimeSeconds);
    }

    public RentAcceptorPacket(String command, BlockPos pos, boolean shouldResetPlot) {
        this(command, pos, 0, 0, "", "", 0, (byte)0, shouldResetPlot, 0);
    }

    public RentAcceptorPacket(String command, BlockPos pos) {
        this(command, pos, 0, 0, "", "", 0, (byte)0, false, 0);
    }

    public RentAcceptorPacket(FriendlyByteBuf buf) {
        command = buf.readUtf(100).trim();
        pos = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
        maxRentTicks = buf.readFloat();
        costToFill = buf.readLong();
        type = buf.readUtf(com.ashley.cplots.api.util.helper.RentType.MAX_LENGTH).trim();
        fileKey = buf.readUtf(com.ashley.cplots.api.util.helper.PlotKey.MAX_LENGTH);
        ruleSetIndex = buf.readInt();
        ruleOverrideIndex = buf.readByte();
        autoResetPlot = buf.readBoolean();
        plotResetTimeSeconds = buf.readInt();
    }

    public void toBytes (FriendlyByteBuf buf) {
        buf.writeUtf(command, 100);
        buf.writeInt(pos.getX());
        buf.writeInt(pos.getY());
        buf.writeInt(pos.getZ());
        buf.writeFloat(maxRentTicks);
        buf.writeLong(costToFill);
        buf.writeUtf(type, com.ashley.cplots.api.util.helper.RentType.MAX_LENGTH);
        buf.writeUtf(fileKey, com.ashley.cplots.api.util.helper.PlotKey.MAX_LENGTH);
        buf.writeInt(ruleSetIndex);
        buf.writeByte(ruleOverrideIndex);
        buf.writeBoolean(autoResetPlot);
        buf.writeInt(plotResetTimeSeconds);
    }

    public void handle (Supplier<NetworkEvent.Context> ctx) {

        ctx.get().enqueueWork(() -> {

            ServerPlayer player = ctx.get().getSender();

            if (!PacketAccess.nearby(player, pos) || player.isSpectator()) return;
            if (!java.util.Set.of("syncoptions","syncrule","syncautoplotreset","payrent","stoprent","loadplot").contains(command.toLowerCase(java.util.Locale.ROOT))) return;
            boolean adminCommand = command.equalsIgnoreCase("syncoptions") || command.equalsIgnoreCase("syncrule")
                    || command.equalsIgnoreCase("syncautoplotreset") || command.equalsIgnoreCase("loadplot");
            if (adminCommand && !PacketAccess.administrator(player,pos)) return;
            if (command.equalsIgnoreCase("syncrule") && !PacketAccess.validRule(ruleSetIndex, ruleOverrideIndex)) return;
            if (command.equalsIgnoreCase("syncoptions") && (!com.ashley.cplots.api.util.helper.RentDuration.validHours(maxRentTicks)
                    || costToFill < 0 || plotResetTimeSeconds < 0
                    || !com.ashley.cplots.api.util.helper.PlotKey.validReference(fileKey)
                    || RentAcceptorTypesFile.list.keySet().stream().noneMatch(t -> t.equalsIgnoreCase(type))
                    || !fileKey.isEmpty() && !com.ashley.cplots.file.PlotsFile.list.containsKey(fileKey))) return;

            if (player != null) {

                Location location = new Location(player.level(), pos);

                //Checks if the Tile Entity is a Region Protector.
                if (location.getBlockEntity() instanceof RentAcceptorBlockEntity rentAcceptor) {

                    RegionTeam residentTeam = rentAcceptor.getResidentTeam();

                    if (command.equalsIgnoreCase("syncoptions")) {
                        rentAcceptor.maxRentHours = maxRentTicks;
                        rentAcceptor.costToFillRentTime = costToFill;
                        rentAcceptor.rentType = RentAcceptorTypesFile.canonicalType(type);
                        rentAcceptor.fileKey = fileKey;
                        rentAcceptor.plotResetTimeSeconds = plotResetTimeSeconds;
                    }

                    //Handles syncing rule.
                    else if (command.equalsIgnoreCase("syncrule")) {
                        rentAcceptor.regionRuleSetOverride.ruleSets[ruleSetIndex] = RegionRuleSet.RuleOverrideType.fromIndex(ruleOverrideIndex);
                    }

                    else if (command.equalsIgnoreCase("payrent")) {

                        String error = com.ashley.cplots.api.util.helper.RentPayments.pay(player, rentAcceptor);
                        if (error != null) SafeClientMessage.send(player, error);
                        return; // Payment commits its own ledger/view updates, including failure rollback.
                    }
                    else if (command.equalsIgnoreCase("stoprent")) {
                        if (residentTeam == null && !PacketAccess.isAdministrator(player)) return;

                        if (residentTeam != null && !PacketAccess.isAdministrator(player)) {

                            if (!residentTeam.isMember(player)) {
                                SafeClientMessage.send(player, "You are not a member of the team!");

                                return;
                            }

                            if (!residentTeam.isOfficer(player)) {
                                SafeClientMessage.send(player, "Only officers can stop rent!");
                                return;
                            }
                        }

                        rentAcceptor.emptyRentTime();
                    }

                    else if (command.equalsIgnoreCase("syncautoplotreset")) {
                        rentAcceptor.autoPlotReset = autoResetPlot;
                    }

                    else if (command.equalsIgnoreCase("loadplot")) {

                        if (rentAcceptor.regionProtector != null && PacketAccess.isAdministrator(player)) {
                            if (rentAcceptor.regionProtector.loadPlot((ServerLevel) player.level(), player)) rentAcceptor.isPlotReset = true;
                        } else if (rentAcceptor.regionProtector == null) {
                            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Plot operation failed: No Region Protector is linked to this Rent Acceptor.")
                                    .withStyle(net.minecraft.ChatFormatting.RED));
                        }
                    }

                    rentAcceptor.markUpdated();
                }
            }
        });

        ctx.get().setPacketHandled(true);
    }
}
