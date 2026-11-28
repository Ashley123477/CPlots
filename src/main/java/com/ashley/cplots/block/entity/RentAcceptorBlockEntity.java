package com.ashley.cplots.block.entity;

import com.ashley.ceconomy.api.currency.network.CurrencyNetworkHelper;
import com.ashley.ceconomy.api.currency.network.ICurrencyNetwork;
import com.ashley.ceconomy.api.security.ISecuredBlock;
import com.ashley.ceconomy.api.security.SecurityProfile;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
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
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.helper.LogHelper;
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

    public long systemTimeSeconds = System.currentTimeMillis() / 1000;
    public float maxRentHours = 1;
    public long lastRentRefreshTimeSeconds = systemTimeSeconds - Integer.MAX_VALUE;
    public long lastRentDepleteTimeSeconds = Long.MAX_VALUE;
    public long costToFillRentTime = 1;
    public long rentExpirySeconds;

    public boolean isPlotReset = true;
    public boolean autoPlotReset = false;
    public long plotResetTimeSeconds = 60;

    public String fileKey = "";
    private long definitionRevision = Long.MIN_VALUE;
    private boolean registeredWithLedger;

    public RentAcceptorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityRegistry.RENT_ACCEPTOR.get(), pos, state);
        this.securityProfile = new SecurityProfile();
    }

    @Override public void onLoad() {
        super.onLoad();
        com.ashley.cplots.persistence.PersistentPlots.loadRent(this);
        registeredWithLedger = com.ashley.cplots.persistence.PersistentPlots.active() && !level.isClientSide;
    }

    @Override public void markUpdated() {
        com.ashley.cplots.persistence.PersistentPlots.captureRent(this);
        super.markUpdated();
    }

    public void injectValuesFromFile() {

        if (residentTeamID != null || !isPlotReset || fileKey.isEmpty()) {
            return;
        }

        PlotsFile.PlotEntry entry = PlotsFile.list.get(fileKey);

        if (entry == null) {
            // Deleted definitions retain saved acceptor settings and protection.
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
        if (level != null && !level.isClientSide) {
            var team = getResidentTeam();
            securityProfile.setOwnerID(team == null ? null : team.getOwnerUUID());
            securityProfile.setOwnerName(team == null ? "" : team.getName());
        }
        return securityProfile;
    }

    @Override
    public void applySecurityProfile(Player player) {
        if (player == null) return;

        // Extract the team name without the UUID part
        String[] splitName = residentTeamName.split("#");
        String teamName = splitName.length > 0 ? splitName[0] : residentTeamName;

        RegionTeam regionTeam = getResidentTeam();

        if (regionTeam != null) {
            UUID ownerID = regionTeam.getMembers().stream()
                    .filter(RegionTeamMember::isOwner)
                    .map(RegionTeamMember::getID)
                    .findFirst()
                    .orElse(null);

            if (ownerID != null) {
                securityProfile.setOwnerID(ownerID);
                securityProfile.setOwnerName(regionTeam.getName());

            }
        } else {
            securityProfile.setOwner(player);
        }
    }

    public RegionTeam getResidentTeam() {
        return RegionTeamHelper.getTeam(residentTeamID);
    }

    public void setResidentTeam(RegionTeam team) {
        RegionTeam previous = getResidentTeam();
        if (previous != null && previous != team) previous.removeRentAcceptorPosition(getLocation());
        residentTeamID = team.getId();
        residentTeamName = team.getName();
        isPlotReset = false;
        getSecurityProfile();
        team.addRentAcceptorPosition(this);
        markUpdated();
    }

    public void clearResidentTeam() {
        RegionTeam previous = getResidentTeam();
        if (previous != null) previous.removeRentAcceptorPosition(getLocation());
        residentTeamName = "";
        residentTeamID = null;
        securityProfile.setOwnerID(null);
        securityProfile.setOwnerName("");
        com.ashley.cplots.persistence.PersistentPlots.captureRent(this);
    }

    public void refreshSystemTimeSeconds() {
        // Clients and detached NBT views retain the last synchronized logical clock.
        // A local epoch clock cannot interpret deadlines adjusted by maintenance.
        if (level == null || level.isClientSide) return;
        systemTimeSeconds = com.ashley.cplots.persistence.PersistentPlots.active()
                ? com.ashley.cplots.persistence.PersistentPlots.now() : System.currentTimeMillis() / 1000;
    }

    public float getMaxRentSeconds() {
        return getMaxRentDurationSeconds();
    }

    public int getMaxRentDurationSeconds() {
        return com.ashley.cplots.api.util.helper.RentDuration.seconds(maxRentHours);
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
        return (int)Math.min(Integer.MAX_VALUE, Math.max(0, rentExpirySeconds - systemTimeSeconds));
    }

    public long getCostToRefillRentTime() {
        if (costToFillRentTime <= 0) return 0;
        return com.ashley.cplots.api.util.helper.RentPrice.quote(
                costToFillRentTime, getMaxRentDurationSeconds(), getRemainingRentSeconds());
    }

    public void addRentTime(int minutes) {
        if (residentTeamID == null) return;
        rentExpirySeconds = Math.addExact(rentExpirySeconds, minutes * 60L);
        markUpdated();
    }

    public void refillRentTime() {
        refreshSystemTimeSeconds();
        lastRentRefreshTimeSeconds = systemTimeSeconds;
        rentExpirySeconds = Math.addExact(systemTimeSeconds, getMaxRentDurationSeconds());
        markUpdated();
    }

    public void emptyRentTime() {
        refreshSystemTimeSeconds();
        lastRentRefreshTimeSeconds = systemTimeSeconds - Integer.MAX_VALUE;
        lastRentDepleteTimeSeconds = systemTimeSeconds;
        rentExpirySeconds = systemTimeSeconds;
        clearResidentTeam();
        markUpdated();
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

        if (level.isClientSide) return;
        if (!rentAcceptor.registeredWithLedger) {
            com.ashley.cplots.persistence.PersistentPlots.loadRent(rentAcceptor);
            rentAcceptor.registeredWithLedger = com.ashley.cplots.persistence.PersistentPlots.active();
        }
        com.ashley.cplots.persistence.PersistentPlots.expireIfNeeded();
        rentAcceptor.refreshSystemTimeSeconds();

        if (rentAcceptor.systemTimeSeconds == 0) {
            rentAcceptor.refreshSystemTimeSeconds();
            rentAcceptor.markUpdated();
        }

        if (rentAcceptor.getRemainingRentSeconds() > 0) {

            rentAcceptor.lastRentDepleteTimeSeconds = Long.MAX_VALUE;

            if (!level.isClientSide()) {

                if (rentAcceptor.getResidentTeam() == null) {
                    rentAcceptor.emptyRentTime();
                    rentAcceptor.markUpdated();
                    return;
                }

                //LogHelper.log(CPlotsRef.MODNAME, "REMAINING: " + rentAcceptor.lastRentRefreshTimeSeconds);
                //LogHelper.log(CPlotsRef.MODNAME, "MAX: " + rentAcceptor.systemTimeSeconds);

            }
        }

        else if (rentAcceptor.residentTeamID != null) {
            rentAcceptor.lastRentDepleteTimeSeconds = rentAcceptor.rentExpirySeconds;
            rentAcceptor.clearResidentTeam();
            level.sendBlockUpdated(pos,state,state,3);
        }

        if (!level.isClientSide() && level.getGameTime() % 20 == 0) {

            if (rentAcceptor.residentTeamID != null) {

                RegionTeam team = RegionTeamHelper.getTeam(rentAcceptor.residentTeamID);
                if (team != null) team.addRentAcceptorPosition(rentAcceptor);
            }
        }

        if (!level.isClientSide() && level.getGameTime() % 20 == 10) {

            rentAcceptor.refreshSystemTimeSeconds();
            rentAcceptor.markUpdated();

            if (rentAcceptor.residentTeamID == null && rentAcceptor.isPlotReset && (rentAcceptor.definitionRevision != PlotsFile.revision || rentAcceptor.dirtyDate != DirtyFile.dirtyDate)) {
                rentAcceptor.definitionRevision = PlotsFile.revision;
                rentAcceptor.dirtyDate = DirtyFile.dirtyDate;
                rentAcceptor.injectValuesFromFile();
            }

            if (!com.ashley.cplots.persistence.PersistentPlots.ledger().paused && rentAcceptor.autoPlotReset && rentAcceptor.getResidentTeam() == null && !rentAcceptor.isPlotReset) {

                if (rentAcceptor.getSecondsSinceRentDeplete() >= rentAcceptor.plotResetTimeSeconds) {

                    if (rentAcceptor.regionProtector != null) {

                        if (rentAcceptor.regionProtector.loadPlotAutomatically((ServerLevel) rentAcceptor.level)) {
                            rentAcceptor.isPlotReset = true;
                            rentAcceptor.markUpdated();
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
        BankBlockEntity bank = (BankBlockEntity) CurrencyNetworkHelper.getConnectedBankWithMostCurrency(new com.ashley.ceconomy.api.location.Location(level, worldPosition));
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
        // Vanilla spectator interaction opens this provider without our position payload.
        // Returning no menu prevents a screen packet and safely denies transactions.
        if (player.isSpectator()) return null;
        return new RentAcceptorMenu(containerID, playerInv, this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        refreshSystemTimeSeconds();
        return super.getUpdateTag(registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);

        regionRuleSetOverride.loadFromNBT(tag);

        dirtyDate = tag.getLong("DirtyDate");

        if (tag.contains("SecurityProfile")) {
            securityProfile.readFromNBT(tag.getCompound("SecurityProfile"));
        }

        residentTeamID = tag.hasUUID("ResidentTeam") ? tag.getUUID("ResidentTeam") : null;
        residentTeamName = tag.getString("ResidentTeamName");
        rentType = tag.contains("RentType") ? tag.getString("RentType") : "";

        systemTimeSeconds = tag.getLong("SystemTime");
        maxRentHours = tag.getFloat("MaxRentTime");
        lastRentRefreshTimeSeconds = tag.getLong("LastRentRefreshTime");
        lastRentDepleteTimeSeconds = tag.getLong("LastRentDepleteTime");
        // Epoch saves remain readable. Obsolete nanoTime clocks are deliberately not recovered.
        rentExpirySeconds = tag.contains("RentExpirySeconds") ? tag.getLong("RentExpirySeconds")
                : tag.getInt("ClockVersion") == 1 ? lastRentRefreshTimeSeconds + (long)Math.ceil(getMaxRentSeconds()) : 0;
        refreshSystemTimeSeconds();
        costToFillRentTime = tag.getLong("CostToFillRentTime");

        isPlotReset = tag.getBoolean("IsPlotReset");
        autoPlotReset = tag.getBoolean("AutoPlotReset");
        plotResetTimeSeconds = tag.getLong("PlotResetTime");

        fileKey = tag.getString("FileKey");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);

        regionRuleSetOverride.saveToNBT(tag);

        tag.putLong("DirtyDate", dirtyDate);

            CompoundTag securityTag = new CompoundTag();
            securityProfile.writeToNBT(securityTag);
            tag.put("SecurityProfile", securityTag);

        if (residentTeamID != null) tag.putUUID("ResidentTeam", residentTeamID);
        tag.putString("ResidentTeamName", residentTeamName);
        tag.putString("RentType", rentType);

        tag.putLong("SystemTime", systemTimeSeconds);
        tag.putInt("ClockVersion", 2);
        tag.putLong("RentExpirySeconds", rentExpirySeconds);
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


