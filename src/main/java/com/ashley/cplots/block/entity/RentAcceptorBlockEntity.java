package com.ashley.cplots.block.entity;

import com.ashley.ceconomynextgen.api.currency.network.CurrencyNetworkHelper;
import com.ashley.ceconomynextgen.api.currency.network.ICurrencyNetwork;
import com.ashley.ceconomynextgen.api.security.ISecuredBlock;
import com.ashley.ceconomynextgen.api.security.SecurityProfile;
import com.ashley.ceconomynextgen.block.entity.BankBlockEntity;
import com.ashley.cplots.api.util.BlockEntityContainerBase;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.api.util.helper.SecurityHelper;
import com.ashley.cplots.file.DirtyFile;
import com.ashley.cplots.file.PlotsFile;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.screen.menu.RentAcceptorMenu;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.cplots.team.RegionTeamMember;
import com.calemi.ccore.api.general.Location;
import com.calemi.ccore.api.general.helper.LogHelper;
import dev.ftb.mods.ftblibrary.util.NetworkHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class RentAcceptorBlockEntity extends BlockEntityContainerBase implements ICurrencyNetwork, ISecuredBlock {

    public Location bankLocation;
    public RegionProtectorBlockEntity regionProtector;
    private SecurityProfile securityProfile;

    public final RegionRuleSet regionRuleSetOverride = new RegionRuleSet();

    public long dirtyDate = 0;

    public UUID residentTeamID;
    public String residentTeamName = "";
    public String rentType = "";

    public long systemTimeSeconds = System.nanoTime() / 1000000000;
    public float maxRentHours = 1;
    public long lastRentRefreshTimeSeconds = 0;
    public long lastRentDepleteTimeSeconds = Integer.MAX_VALUE;
    public long costToFillRentTime = 1;

    public boolean isPlotReset = true;
    public boolean autoPlotReset = false;
    public long plotResetTimeSeconds = 60;

    public String fileKey = "";

    public RentAcceptorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityRegistry.RENT_ACCEPTOR.get(), pos, state);
        this.securityProfile = new SecurityProfile();
    }

    public void injectValuesFromFile() {

        if (fileKey.isEmpty()) {
            return;
        }

        PlotsFile.PlotEntry entry = PlotsFile.list.get(fileKey);

        if (entry == null) {
            System.out.println("[" + CPlotsRef.MODNAME + "]: Could not find plot: " + fileKey + " in file!");
            return;
        }

        rentType = entry.getRentType();
        costToFillRentTime = entry.getRentCost();
        maxRentHours = entry.getRentTimeHours();
        autoPlotReset = entry.isAutoReset();
        plotResetTimeSeconds = entry.getResetTimeSeconds();
        markUpdated();
    }


    @Override
    public SecurityProfile getSecurityProfile() {
        return securityProfile;
    }

    @Override
    public void applySecurityProfile(Player player) {
        if (player == null) return;

        // Extract the team name without the UUID part
        String[] splitName = residentTeamName.split("#");
        String teamName = splitName.length > 0 ? splitName[0] : residentTeamName;

        RegionTeam regionTeam = RegionTeamsFile.getTeamByName(teamName);

        if (regionTeam != null) {
            UUID ownerID = regionTeam.getMembers().stream()
                    .filter(RegionTeamMember::isOwner)
                    .map(RegionTeamMember::getID)
                    .findFirst()
                    .orElse(null);

            if (ownerID != null) {
                securityProfile.setOwnerID(ownerID);
                securityProfile.setOwnerName(regionTeam.getName());

                System.out.println("[DEBUG] Security profile set to team: " + regionTeam.getName() + " (" + ownerID + ")");

                // Apply team-based security logic
                for (RegionTeamMember member : regionTeam.getMembers()) {
                    if (!member.getID().equals(ownerID)) {
                        System.out.println("[DEBUG] Added team member access: " + member.getName());
                        // Potentially add team members to access if logic exists
                    }
                }
            }
        } else {
            securityProfile.setOwner(player);
            System.out.println("[DEBUG] No team found, applying individual security for: " + player.getName().getString());
        }
    }

    public RegionTeam getResidentTeam() {
        return RegionTeamHelper.getTeam(residentTeamID);
    }

    public void setResidentTeam(RegionTeam team) {
        residentTeamID = team.getId();
        residentTeamName = team.getName();
        isPlotReset = false;
    }

    public void clearResidentTeam() {
        residentTeamName = "";
        residentTeamID = null;
        securityProfile.setOwnerID(null);
        securityProfile.setOwnerName("");
    }

    public void refreshSystemTimeSeconds() {
        systemTimeSeconds = System.nanoTime() / 1000000000;
    }

    public float getMaxRentSeconds() {
        return maxRentHours * 60 * 60;
    }

    public int getSecondsSinceRentRefresh() {

        float secondsSinceRefresh = systemTimeSeconds - lastRentRefreshTimeSeconds;
        secondsSinceRefresh = Mth.clamp(secondsSinceRefresh, 0, Integer.MAX_VALUE);

        return Math.round(secondsSinceRefresh);
    }


    public int getSecondsSinceRentDeplete() {

        float secondsSinceDeplete = systemTimeSeconds - lastRentDepleteTimeSeconds;
        secondsSinceDeplete = Mth.clamp(secondsSinceDeplete, 0, Integer.MAX_VALUE);

        return Math.round(secondsSinceDeplete); // Use Math.round for float to int conversion
    }


    public int getRemainingRentSeconds() {

        float remainingRentSeconds = getMaxRentSeconds() - getSecondsSinceRentRefresh();
        remainingRentSeconds = Math.max(remainingRentSeconds, 0);

        return Math.round(remainingRentSeconds); // Ensure correct float to int conversion
    }

    public long getCostToRefillRentTime() {

        float valueF = ((float)getMaxRentSeconds() - (float)getRemainingRentSeconds()) * (float)costToFillRentTime / (float)getMaxRentSeconds();
        long value = (long)valueF;

        if (value == 0) {
            return 1;
        }

        return value;
    }

    public void addRentTime(int minutes) {
        lastRentRefreshTimeSeconds += minutes * 60L;
    }

    public void refillRentTime() {
        lastRentRefreshTimeSeconds = systemTimeSeconds;
    }

    public void emptyRentTime() {
        lastRentRefreshTimeSeconds = systemTimeSeconds - Integer.MAX_VALUE;
        lastRentDepleteTimeSeconds = systemTimeSeconds;
    }

    public int getTimeUntilPlotReset() {
        return (int)(plotResetTimeSeconds - getSecondsSinceRentDeplete());
    }

    public String getFormattedTime(int seconds) {

        long timeInSeconds = seconds % 60;
        long timeInMinutes = (seconds / 60) % 60;
        long timeInHours = (seconds / (60 * 60)) % 24;
        long timeInDays = seconds / (60 * 60 * 24);

        return timeInDays + "d | " + timeInHours + "h | " + timeInMinutes + "m | " + timeInSeconds + "s";
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RentAcceptorBlockEntity rentAcceptor) {

        if (rentAcceptor.systemTimeSeconds == 0) {
            rentAcceptor.refreshSystemTimeSeconds();
            rentAcceptor.markUpdated();
        }

        if (rentAcceptor.getRemainingRentSeconds() > 0) {

            rentAcceptor.lastRentDepleteTimeSeconds = Integer.MAX_VALUE;

            if (!level.isClientSide()) {

                if (rentAcceptor.getResidentTeam() == null) {
                    rentAcceptor.emptyRentTime();
                    rentAcceptor.markUpdated();
                    return;
                }

                //LogHelper.log(CPlotsRef.MODNAME, "REMAINING: " + rentAcceptor.lastRentRefreshTimeSeconds);
                //LogHelper.log(CPlotsRef.MODNAME, "MAX: " + rentAcceptor.systemTimeSeconds);

                if (rentAcceptor.lastRentRefreshTimeSeconds > rentAcceptor.systemTimeSeconds) {
                    rentAcceptor.refillRentTime();
                    rentAcceptor.markUpdated();
                    return;
                }
            }
        }

        else if (rentAcceptor.residentTeamID != null) {
            rentAcceptor.clearResidentTeam();
            rentAcceptor.lastRentDepleteTimeSeconds = rentAcceptor.systemTimeSeconds;
            rentAcceptor.markUpdated();
        }

        if (!level.isClientSide() && level.getGameTime() % 20 == 0) {

            if (rentAcceptor.residentTeamID != null) {

                RegionTeam team = RegionTeamHelper.getTeam(rentAcceptor.residentTeamID);
                team.addRentAcceptorPosition(rentAcceptor);
            }
        }

        if (!level.isClientSide() && level.getGameTime() % 20 == 10) {

            rentAcceptor.refreshSystemTimeSeconds();
            rentAcceptor.markUpdated();

            if (rentAcceptor.dirtyDate != DirtyFile.dirtyDate) {
                rentAcceptor.dirtyDate = DirtyFile.dirtyDate;
                rentAcceptor.injectValuesFromFile();
            }

            if (rentAcceptor.autoPlotReset && rentAcceptor.getResidentTeam() == null && !rentAcceptor.isPlotReset) {

                if (rentAcceptor.getSecondsSinceRentDeplete() >= rentAcceptor.plotResetTimeSeconds) {

                    if (rentAcceptor.regionProtector != null) {

                        if (rentAcceptor.regionProtector.loadPlot((ServerLevel) rentAcceptor.level)) {
                            rentAcceptor.isPlotReset = true;
                        }
                    }
                }
            }
        }
    }

    /**
     * Network Methods
     */

    @Override
    public Direction[] getConnectedDirections() {
        return Direction.values();
    }

    public BankBlockEntity getBank() {
        BankBlockEntity bank = (BankBlockEntity) CurrencyNetworkHelper.getConnectedBankWithMostCurrency(getLocation());
        if (bank == null) bankLocation = null;
        return bank;
    }

    /**
     * Container Methods
     */

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.rent_acceptor");
    }

    @Override
    public int getContainerSize() {
        return 0;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerID, Inventory playerInv, Player player) {
        return new RentAcceptorMenu(containerID, playerInv, this);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);

        regionRuleSetOverride.loadFromNBT(tag);

        dirtyDate = tag.getLong("DirtyDate");

        if (tag.contains("SecurityProfile")) {
            securityProfile.readFromNBT(tag.getCompound("SecurityProfile"));
        }

        if (tag.hasUUID("ResidentTeam")) residentTeamID = tag.getUUID("ResidentTeam");
        residentTeamName = tag.getString("ResidentTeamName");
        rentType = tag.contains("RentType") ? tag.getString("RentType") : "";

        systemTimeSeconds = tag.getLong("SystemTime");
        maxRentHours = tag.getFloat("MaxRentTime");
        lastRentRefreshTimeSeconds = tag.getLong("LastRentRefreshTime");
        lastRentDepleteTimeSeconds = tag.getLong("LastRentDepleteTime");
        costToFillRentTime = tag.getLong("CostToFillRentTime");

        isPlotReset = tag.getBoolean("IsPlotReset");
        autoPlotReset = tag.getBoolean("AutoPlotReset");
        plotResetTimeSeconds = tag.getLong("PlotResetTime");

        fileKey = tag.getString("FileKey");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);

        regionRuleSetOverride.saveToNBT(tag);

        tag.putLong("DirtyDate", dirtyDate);

            CompoundTag securityTag = new CompoundTag();
            securityProfile.writeToNBT(securityTag);
            tag.put("SecurityProfile", securityTag);

        if (residentTeamID != null) tag.putUUID("ResidentTeam", residentTeamID);
        tag.putString("ResidentTeamName", residentTeamName);
        tag.putString("RentType", rentType);

        tag.putLong("SystemTime", systemTimeSeconds);
        tag.putFloat("MaxRentTime", maxRentHours);
        tag.putLong("LastRentRefreshTime", lastRentRefreshTimeSeconds);
        tag.putLong("LastRentDepleteTime", lastRentDepleteTimeSeconds);
        tag.putLong("CostToFillRentTime", costToFillRentTime);

        tag.putBoolean("IsPlotReset", isPlotReset);
        tag.putBoolean("AutoPlotReset", autoPlotReset);
        tag.putLong("PlotResetTime", plotResetTimeSeconds);

        tag.putString("FileKey", fileKey);
    }
}