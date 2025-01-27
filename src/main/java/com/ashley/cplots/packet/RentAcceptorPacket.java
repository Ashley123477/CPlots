package com.ashley.cplots.packet;

import com.ashley.ceconomynextgen.api.currency.CurrencyHelper;
import com.ashley.ceconomynextgen.item.WalletItem;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.api.util.helper.RentAcceptorTypeHelper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.RentAcceptorTypesFile;
import com.ashley.cplots.team.RegionTeam;
import com.calemi.ccore.api.general.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

import static com.ashley.cplots.api.util.helper.TeamHelper.isFTBTeamsLoaded;

public class RentAcceptorPacket {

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
        type = buf.readUtf(100).trim();
        fileKey = buf.readUtf(100).trim();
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
        buf.writeUtf(type, 100);
        buf.writeUtf(fileKey, 100);
        buf.writeInt(ruleSetIndex);
        buf.writeByte(ruleOverrideIndex);
        buf.writeBoolean(autoResetPlot);
        buf.writeInt(plotResetTimeSeconds);
    }

    public void handle (Supplier<NetworkEvent.Context> ctx) {

        ctx.get().enqueueWork(() -> {

            ServerPlayer player = ctx.get().getSender();

            if (player != null) {

                Location location = new Location(player.level(), pos);

                //Checks if the Tile Entity is a Region Protector.
                if (location.getBlockEntity() instanceof RentAcceptorBlockEntity rentAcceptor) {

                    RegionTeam residentTeam = rentAcceptor.getResidentTeam();

                    if (command.equalsIgnoreCase("syncoptions")) {
                        rentAcceptor.maxRentHours = maxRentTicks;
                        rentAcceptor.costToFillRentTime = costToFill;
                        rentAcceptor.rentType = type;
                        rentAcceptor.fileKey = fileKey;
                        rentAcceptor.plotResetTimeSeconds = plotResetTimeSeconds;
                    }

                    //Handles syncing rule.
                    else if (command.equalsIgnoreCase("syncrule")) {
                        rentAcceptor.regionRuleSetOverride.ruleSets[ruleSetIndex] = RegionRuleSet.RuleOverrideType.fromIndex(ruleOverrideIndex);
                    }

                    else if (command.equalsIgnoreCase("payrent")) {

                        //TEAM CHECK
                        ClientRentAcceptorWarningPacket.send(player, "");
                        if (RegionTeamHelper.getTeam(player) == null) {
                            if (isFTBTeamsLoaded()) {
                                ClientRentAcceptorWarningPacket.send(player, "You need to create a FTBTeams party first!");
                            } else {
                                ClientRentAcceptorWarningPacket.send(player, "You need to create a team first!");
                                ClientRentAcceptorWarningPacket.send(player, "Use: /cplots team create <teamname>");
                            }
                            return;
                        }

                        if (residentTeam != null) {

                            if (!RegionTeamHelper.getTeam(player).equals(residentTeam) && !player.isCreative()) {
                                ClientRentAcceptorWarningPacket.send(player, "You are not a member of the team!");
                                return;
                            }
                        }

                        //TYPE LIMIT CHECK

                        int rentTypeCount = RentAcceptorTypeHelper.calculateRentTypeCount(player, rentAcceptor.rentType);
                        int rentTypeLimit = RentAcceptorTypesFile.getLimit(rentAcceptor.rentType);

                        if (rentAcceptor.getResidentTeam() == null) {

                            if (rentTypeCount >= rentTypeLimit) {
                                ClientRentAcceptorWarningPacket.send(player, "You have reached your limit for this rent type!");
                                ClientRentAcceptorWarningPacket.send(player, "Limit for [" + rentAcceptor.rentType + "] is " + rentTypeLimit);
                                return;
                            }
                        }

                        //MONEY CHECK

                        ItemStack walletStack = CurrencyHelper.getCurrentWallet(player);
                        boolean usingWallet = false;
                        long currencyAmount = 0;

                        // If no resident team exists, the bank cannot be used, so ensure the player has a wallet
                        if (rentAcceptor.getResidentTeam() == null) {
                            if (walletStack.isEmpty()) {
                                ClientRentAcceptorWarningPacket.send(player, "No Wallet found, initial payment must be from the wallet.");
                                return;
                            }

                            // Read currency from the wallet
                            if (walletStack.getItem() instanceof WalletItem wallet) {
                                currencyAmount = CurrencyHelper.readFromNBT(walletStack.getOrCreateTag());
                                usingWallet = true;
                            } else {
                                ClientRentAcceptorWarningPacket.send(player, "Invalid wallet item!");
                                return;
                            }
                        } else {
                            // Resident team exists, prioritize wallet first
                            if (!walletStack.isEmpty() && walletStack.getItem() instanceof WalletItem wallet) {
                                currencyAmount = CurrencyHelper.readFromNBT(walletStack.getOrCreateTag());
                                usingWallet = true;
                            }

                            // If wallet funds are insufficient, check the bank
                            if (currencyAmount < rentAcceptor.getCostToRefillRentTime() && rentAcceptor.getBank() != null && rentAcceptor.getBank().getCurrencyInventory() != null) {
                                currencyAmount += rentAcceptor.getBank().getCurrencyInventory().getCurrency();
                            }

                            if (currencyAmount == 0) {
                                boolean hasWallet = !walletStack.isEmpty();
                                boolean hasBank = rentAcceptor.getBank() != null && rentAcceptor.getBank().getCurrencyInventory() != null;

                                if (hasWallet && hasBank) {
                                    // Wallet and bank are available but don't have enough funds
                                    ClientRentAcceptorWarningPacket.send(player, "Could not find sufficient funds in Wallet or connected Bank!");
                                } else if (hasWallet) {
                                    // Wallet is present but no bank connected
                                    ClientRentAcceptorWarningPacket.send(player, "Could not find sufficient funds in Wallet!");
                                } else if (hasBank) {
                                    // Bank is connected but no wallet found
                                    ClientRentAcceptorWarningPacket.send(player, "No Wallet found! Could not find sufficient funds in connected Bank.");
                                } else {
                                    // No wallet and no bank connected
                                    ClientRentAcceptorWarningPacket.send(player, "No Wallet found and no Bank connected!");
                                }
                                return;
                            }

                        }

                        long refillCost = rentAcceptor.getCostToRefillRentTime();

                        // Check if the player has enough money
                        if (currencyAmount < refillCost) {
                            ClientRentAcceptorWarningPacket.send(player, "You do not have enough money!");
                            return;
                        }

                        // Process the payment - prioritize wallet, then fallback to bank
                        if (usingWallet && walletStack.getItem() instanceof WalletItem) {
                            long walletCurrency = CurrencyHelper.readFromNBT(walletStack.getOrCreateTag());

                            if (walletCurrency >= refillCost) {
                                // Deduct from wallet
                                CurrencyHelper.writeToNBT(walletStack.getOrCreateTag(), walletCurrency - refillCost);
                            } else if (rentAcceptor.getBank() != null) {
                                // Deduct remaining from bank if wallet doesn't have enough
                                rentAcceptor.getBank().getCurrencyInventory().withdrawCurrency(refillCost - walletCurrency);
                                CurrencyHelper.writeToNBT(walletStack.getOrCreateTag(), 0);
                            }
                        } else if (rentAcceptor.getBank() != null) {
                            // Deduct from the bank as a last resort
                            rentAcceptor.getBank().getCurrencyInventory().withdrawCurrency(refillCost);
                        }

                        // Finalize the rent process
                        rentAcceptor.refillRentTime();
                        rentAcceptor.setResidentTeam(RegionTeamHelper.getTeam(player));
                        rentAcceptor.applySecurityProfile(player);
                    }

                    else if (command.equalsIgnoreCase("stoprent")) {

                        if (residentTeam != null && !player.isCreative()) {

                            if (!RegionTeamHelper.getTeam(player).equals(residentTeam)) {
                                ClientRentAcceptorWarningPacket.send(player, "You are not a member of the team!");

                                return;
                            }

                            if (!residentTeam.isOwner(player)) {
                                ClientRentAcceptorWarningPacket.send(player, "Only officers can stop rent!");
                                return;
                            }
                        }

                        rentAcceptor.emptyRentTime();
                    }

                    else if (command.equalsIgnoreCase("syncautoplotreset")) {
                        rentAcceptor.autoPlotReset = autoResetPlot;
                    }

                    else if (command.equalsIgnoreCase("loadplot")) {

                        if (rentAcceptor.regionProtector != null) {
                            rentAcceptor.isPlotReset = true;
                            rentAcceptor.lastRentDepleteTimeSeconds = Integer.MAX_VALUE;
                            rentAcceptor.regionProtector.loadPlot((ServerLevel) player.level());
                        }
                    }

                    rentAcceptor.markUpdated();
                }
            }
        });

        ctx.get().setPacketHandled(true);
    }
}