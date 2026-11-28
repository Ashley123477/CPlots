package com.ashley.cplots.persistence;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.*;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.registry.BlockRegistry;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Server-thread coordinator. Loaded blocks are views; the ledger owns protection and leases. */
public final class PersistentPlots {
    private static MinecraftServer server;
    private static PlotLedger ledger = new PlotLedger();
    private static int lastExpiryTick;
    private static long lastExpiryEpoch;
    private static boolean expiryPending = true;
    private static boolean tenantNamesDirty;
    public static PlotLedger ledger() { return ledger; }
    public static long epoch() { return System.currentTimeMillis() / 1000; }
    public static long now() { return ledger.now(epoch()); }
    public static boolean active() { return server != null; }
    public static String key(Level level, BlockPos pos) {
        return PlotLedger.key(level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
    }
    public static void start(MinecraftServer value) {
        server = value;
        paymentViewsDirty=false; tenantNamesDirty=false;
        expiryPending = true;
        ledger = FileHelper.readFileOrCreate("PlotLedger", new PlotLedger(), new TypeToken<PlotLedger>() {});
        if (!ledger.indexed) {
            PlotBootstrap.index(value,ledger);
            validate(); save();
        }
        validate();
        boolean provenanceAdded=false;
        for(var l:ledger.leases.values()) if(l.tenant!=null && l.tenancyId==null) {
            l.beginTenancy(); provenanceAdded=true;
        }
        if(provenanceAdded) save();
        RegionHelper.allProfiles.clear();
        for (var record : ledger.regions.values()) {
            Level level = level(record);
            if (level != null) install(record, level);
        }
        expire();
        synchronizeTenantNames();
        rebuildCounts();
    }
    private static void validate() {
        if (ledger.version != 1 || ledger.regions == null || ledger.leases == null || ledger.endedTenancies == null || ledger.pausedSeconds < 0)
            throw new IllegalStateException("Invalid PlotLedger; original file preserved");
        for (var entry : ledger.regions.entrySet()) {
            validateRegion(entry.getKey(), entry.getValue());
        }
        for (var entry : ledger.leases.entrySet()) {
            var l = entry.getValue();
            String reason = l == null ? "null record" : !Objects.equals(entry.getKey(),l.key()) ? "record key differs from dimension/position"
                    : ResourceLocation.tryParse(l.dimension == null ? "" : l.dimension) == null ? "invalid dimension identifier"
                    : !validRules(l.overrides) ? "overrides must contain six values in [0,2]"
                    : !RentDuration.validHours(l.hours) ? "invalid rent hours" : l.cost < 0 ? "negative cost"
                    : l.resetDelay < 0 ? "negative reset delay" : null;
            if (reason != null)
                throw new IllegalStateException("Invalid persisted lease key="+entry.getKey()+" values="+new com.google.gson.Gson().toJson(l)
                        +"; reason="+reason+"; original file preserved");
        }
    }
    public static void validateRegion(String key, PlotLedger.Region r) {
        String reason = r == null ? "null record" : ResourceLocation.tryParse(r.dimension == null ? "" : r.dimension) == null
                ? "invalid dimension identifier" : !Objects.equals(key,r.key()) ? "record key differs from dimension/position"
                : !validRules(r.rules) ? "rules must contain six values in [0,2]" : r.type < 0 || r.type > 2 ? "type must be in [0,2]"
                : ExistingRegionGeometry.error(pos(r),
                    new BlockPos(r.offsetX,r.offsetY,r.offsetZ),new BlockPos(r.sizeX,r.sizeY,r.sizeZ));
        if (reason != null) throw new IllegalStateException("Invalid persisted region key="+key+" values="
                +new com.google.gson.Gson().toJson(r)+"; reason="+reason+"; original file preserved");
    }
    private static boolean validRules(byte[] rules) {
        if (rules == null || rules.length != 6) return false;
        for (byte rule : rules) if (rule < 0 || rule > 2) return false;
        return true;
    }
    public static void stop() { server = null; ledger = new PlotLedger(); expiryPending = true; tenantNamesDirty = false; paymentViewsDirty=false; }
    public static void save() { if (active()) { validate(); FileHelper.saveToFile("PlotLedger", ledger); } }
    public static Level level(PlotLedger.Position p) {
        return server == null ? null : server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, ResourceLocation.parse(p.dimension)));
    }
    public static BlockPos pos(PlotLedger.Position p) { return new BlockPos(p.x,p.y,p.z); }
    private static void position(PlotLedger.Position p, Level level, BlockPos pos) {
        p.dimension = level.dimension().location().toString(); p.x=pos.getX(); p.y=pos.getY(); p.z=pos.getZ();
    }
    private static RegionProfile install(PlotLedger.Region r, Level level) {
        RegionProfile profile = new RegionProfile(level, new Location(level,pos(r)));
        profile.setOffset(new Location(level,r.offsetX,r.offsetY,r.offsetZ));
        profile.setSize(new Location(level,r.sizeX,r.sizeY,r.sizeZ));
        profile.setPriority(r.priority); profile.setGlobal(r.global); profile.setType(RegionProfile.Type.fromIndex(r.type));
        for (int i=0;i<6;i++) profile.getRuleSet().ruleSets[i]=RegionRuleSet.RuleOverrideType.fromIndex(r.rules[i]);
        RegionHelper.allProfiles.put(new RegionHelper.RegionKey(level.dimension(),pos(r)),profile);
        return profile;
    }
    public static void loadProtector(RegionProtectorBlockEntity block) {
        if (!active() || block.getLevel().isClientSide) return;
        var r = ledger.regions.get(key(block.getLevel(),block.getBlockPos()));
        if (r != null) {
            // Keep block-owned migration evidence while applying ledger-owned state.
            var evidence = new net.minecraft.nbt.CompoundTag();
            block.profile.saveToNBT(evidence);
            block.profile = install(r,block.getLevel());
            block.profile.preserveOriginalGeometry(evidence);
        }
        else captureProtector(block);
    }
    public static void captureProtector(RegionProtectorBlockEntity block) {
        if (!active() || block.getLevel()==null || block.getLevel().isClientSide) return;
        var p = block.profile;
        var r = new PlotLedger.Region(); position(r,block.getLevel(),block.getBlockPos());
        r.offsetX=p.getOffset().getX(); r.offsetY=p.getOffset().getY(); r.offsetZ=p.getOffset().getZ();
        r.sizeX=p.getSize().getX(); r.sizeY=p.getSize().getY(); r.sizeZ=p.getSize().getZ();
        r.priority=p.getPriority(); r.type=p.getType().getIndex(); r.global=p.isGlobal();
        for(int i=0;i<6;i++) r.rules[i]=p.getRuleSet().ruleSets[i].getIndex();
        var old=ledger.regions.get(r.key());
        r.leaseKey=p.getRentAcceptor()!=null ? key(block.getLevel(),p.getRentAcceptor().getBlockPos()) : old==null ? null : old.leaseKey;
        validateRegion(r.key(),r);
        ledger.regions.put(r.key(),r);
        RegionHelper.allProfiles.put(new RegionHelper.RegionKey(block.getLevel().dimension(),block.getBlockPos()),p);
        save();
    }
    public static void link(RegionProtectorBlockEntity protector, RentAcceptorBlockEntity rent) {
        if (!active() || protector.getLevel().isClientSide) return;
        var r=ledger.regions.get(key(protector.getLevel(),protector.getBlockPos()));
        if (r!=null) {
            String next=rent==null ? null : key(rent.getLevel(),rent.getBlockPos());
            if (!Objects.equals(r.leaseKey,next)) { r.leaseKey=next; save(); }
        }
    }
    public static void removeProtector(Level level, BlockPos pos) {
        if (!active() || level.isClientSide) return;
        ledger.regions.remove(key(level,pos));
        RegionHelper.allProfiles.remove(new RegionHelper.RegionKey(level.dimension(),pos)); save();
    }
    public static void loadRent(RentAcceptorBlockEntity block) {
        if (!active() || block.getLevel().isClientSide) return;
        var l=ledger.leases.get(key(block.getLevel(),block.getBlockPos()));
        if(l==null) captureRent(block); else { expireIfNeeded(); apply(block,l); }
    }
    public static void apply(RentAcceptorBlockEntity block, PlotLedger.Lease l) {
        block.residentTeamID=l.tenant; block.residentTeamName=l.tenantName;
        block.rentType=l.type; block.fileKey=l.fileKey; block.maxRentHours=l.hours; block.costToFillRentTime=l.cost;
        block.rentExpirySeconds=l.expires; block.lastRentDepleteTimeSeconds=l.resetSince;
        block.autoPlotReset=l.autoReset; block.isPlotReset=l.reset; block.plotResetTimeSeconds=l.resetDelay;
        for(int i=0;i<6;i++) block.regionRuleSetOverride.ruleSets[i]=RegionRuleSet.RuleOverrideType.fromIndex(l.overrides[i]);
        block.refreshSystemTimeSeconds();
        block.getSecurityProfile();
    }
    public static void captureRent(RentAcceptorBlockEntity block) {
        if (!active() || block.getLevel()==null || block.getLevel().isClientSide) return;
        var l=new PlotLedger.Lease(); position(l,block.getLevel(),block.getBlockPos());
        var old=ledger.leases.get(l.key());
        l.tenant=block.residentTeamID; l.tenantName=block.residentTeamName; l.type=block.rentType; l.fileKey=block.fileKey;
        l.expires=block.rentExpirySeconds; l.resetSince=block.lastRentDepleteTimeSeconds; l.hours=block.maxRentHours;
        l.cost=block.costToFillRentTime; l.autoReset=block.autoPlotReset; l.reset=block.isPlotReset; l.resetDelay=block.plotResetTimeSeconds;
        for(int i=0;i<6;i++) l.overrides[i]=block.regionRuleSetOverride.ruleSets[i].getIndex();
        if(old!=null) { l.tenancyId=old.tenancyId; l.securityReleased=old.securityReleased; }
        if(l.tenant!=null && (old==null || !Objects.equals(old.tenant,l.tenant) || l.tenancyId==null)) {
            if(old!=null && old.tenant!=null && old.tenancyId!=null) ledger.endedTenancies.add(old.tenancyId);
            l.beginTenancy();
        }
        else if(old!=null && old.tenant!=null && l.tenant==null) {
            l.releaseSecurity(); ledger.endedTenancies.add(l.tenancyId);
        }
        if (old!=null && Objects.equals(old.tenant,l.tenant) && old.tenantName.equals(l.tenantName) && old.type.equals(l.type)
                && Objects.equals(old.tenancyId,l.tenancyId) && old.securityReleased==l.securityReleased
                && old.fileKey.equals(l.fileKey) && old.expires==l.expires && old.resetSince==l.resetSince && old.hours==l.hours
                && old.cost==l.cost && old.autoReset==l.autoReset && old.reset==l.reset && old.resetDelay==l.resetDelay
                && Arrays.equals(old.overrides,l.overrides)) return;
        ledger.leases.put(l.key(),l); expiryPending = true; save();
        if(old==null || !Objects.equals(old.tenant,l.tenant) || !old.type.equals(l.type)) {
            rebuildCounts(); com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded();
        }
    }

    /** One lease write is the payment commit point. Failed validation/I/O restores the old record and balances. */
    public static void payRent(RentAcceptorBlockEntity block, com.ashley.cplots.team.RegionTeam team, Runnable charge, Runnable refund) {
        if (!active() || block.getLevel()==null || block.getLevel().isClientSide) throw new IllegalStateException("Rent payments require an active server");
        String key=key(block.getLevel(),block.getBlockPos());
        var old=ledger.leases.get(key);
        if (old!=null && old.tenant!=null && !old.tenant.equals(team.getId())) throw new IllegalStateException("Tenant changed before payment");
        var next=new PlotLedger.Lease(); position(next,block.getLevel(),block.getBlockPos());
        next.tenant=team.getId(); next.tenantName=team.getName(); next.type=block.rentType; next.fileKey=block.fileKey;
        next.hours=block.maxRentHours; next.cost=block.costToFillRentTime;
        next.expires=Math.addExact(now(),RentDuration.seconds(next.hours)); next.resetSince=Long.MAX_VALUE;
        next.autoReset=block.autoPlotReset; next.reset=false; next.resetDelay=block.plotResetTimeSeconds;
        for(int i=0;i<6;i++) next.overrides[i]=block.regionRuleSetOverride.ruleSets[i].getIndex();
        if(old!=null && Objects.equals(old.tenant,next.tenant) && old.tenancyId!=null) {
            next.tenancyId=old.tenancyId; next.securityReleased=old.securityReleased;
        } else next.beginTenancy();
        try {
            charge.run();
            ledger.leases.put(key,next);
            save();
        } catch(RuntimeException failure) {
            if(old==null) ledger.leases.remove(key); else ledger.leases.put(key,old);
            try { refund.run(); } catch(RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
        // The canonical lease is committed. Derived indexes/security/views can be rebuilt after a notification failure.
        expiryPending=true;
        try {
            apply(block,next); block.lastRentRefreshTimeSeconds=now(); block.setChanged();
            rebuildCounts();
            com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded();
            block.getLevel().sendBlockUpdated(block.getBlockPos(),block.getBlockState(),block.getBlockState(),3);
        } catch(RuntimeException notification) {
            com.ashley.cplots.main.CPlots.LOGGER.error("Rent committed at {}; derived index/security notification will be retried",block.getBlockPos(),notification);
            paymentViewsDirty=true;
        }
    }

    private static boolean paymentViewsDirty;
    /** UUID remains authoritative; names are display metadata, including leases whose chunks are unloaded. */
    public static void synchronizeTenantNames() {
        if(!active()) return;
        boolean changed=false;
        Map<UUID,String> names=new HashMap<>();
        for(var team:RegionTeamsFile.teams) names.put(team.getId(),team.getName());
        for(var lease:ledger.leases.values()) {
            String name=names.get(lease.tenant);
            if(name!=null && !Objects.equals(name,lease.tenantName)) {
                lease.tenantName=name; changed=true;
            }
        }
        if(changed || tenantNamesDirty) {
            try { save(); tenantNamesDirty=false; }
            catch(RuntimeException failure) {
                if(!tenantNamesDirty) com.ashley.cplots.main.CPlots.LOGGER.error("Tenant-name persistence deferred; canonical team names retained",failure);
                tenantNamesDirty=true;
            }
        }
        if(changed) {
            refreshLoadedRents(); com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded();
        }
    }
    public static PlotLedger.Lease tenant(RegionProfile profile) {
        if (!active() || profile==null) return null;
        expireIfNeeded();
        var r=ledger.regions.get(key(profile.getLevel(),profile.getOrigin().getBlockPos()));
        return r==null ? null : ledger.leases.get(r.leaseKey);
    }
    public static void removeRent(Level level, BlockPos pos) {
        if (!active() || level.isClientSide) return;
        var removed=ledger.leases.remove(key(level,pos));
        if(removed!=null && removed.tenant!=null) {
            removed.releaseSecurity(); ledger.endedTenancies.add(removed.tenancyId);
        }
        save(); rebuildCounts();
        com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded();
    }
    public static void completeReset(RegionProfile profile) {
        var l=tenant(profile);
        if(l==null) return;
        l.releaseSecurity();
        ledger.endedTenancies.add(l.tenancyId);
        l.tenant=null; l.tenantName=""; l.expires=now(); l.resetSince=now(); l.reset=true;
        save(); rebuildCounts(); refreshLoadedRents();
        com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded();
    }
    public static void expire() {
        if (!active()) return;
        // Record the check before synchronization, which can re-enter tenant lookups.
        lastExpiryTick = server.getTickCount(); lastExpiryEpoch = epoch(); expiryPending = false;
        Set<UUID> teams = new HashSet<>();
        for (var team : RegionTeamsFile.teams) teams.add(team.getId());
        if (ledger.expire(lastExpiryEpoch, teams::contains)) {
            save(); rebuildCounts(); refreshLoadedRents();
            com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded();
        }
    }
    /** Hot lookups share one expiry pass per tick. Explicit administrative checks still force a pass. */
    public static void expireIfNeeded() {
        if (active() && (expiryPending || lastExpiryTick != server.getTickCount() || lastExpiryEpoch != epoch())) expire();
    }
    public static void refreshLoadedRents() {
        if (!active()) return;
        for(var l:ledger.leases.values()) {
            Level level=level(l);
            if(level!=null && level.hasChunkAt(pos(l)) && level.getBlockEntity(pos(l)) instanceof RentAcceptorBlockEntity block) {
                apply(block,l); block.setChanged();
                level.sendBlockUpdated(pos(l),block.getBlockState(),block.getBlockState(),3);
            }
        }
    }
    private static void rebuildCounts() {
        if (!active()) return;
        for(var team:RegionTeamsFile.teams) {
            team.getOwnedRentAcceptorPositions().clear();
            for(var l:ledger.leases.values()) if(team.getId().equals(l.tenant))
                team.getOwnedRentAcceptorPositions().add(com.ashley.cplots.team.RegionTeam.RentAcceptorPos.fromCoordinates(l.type,l.dimension,l.x,l.y,l.z));
        }
        RegionTeamsFile.save();
    }
    public static boolean pause(boolean value) {
        expire();
        boolean changed=value ? ledger.pause(epoch()) : ledger.resume(epoch());
        if(changed) { save(); refreshLoadedRents(); } return changed;
    }
    public static int addTime(String key, int minutes) {
        expire(); int count=key==null ? ledger.addTimeToAll(minutes*60L) : ledger.addTime(key,minutes*60L);
        if(count>0) { save(); refreshLoadedRents(); } return count;
    }
    @SubscribeEvent public void tick(ServerTickEvent.Pre event) {
        if(!active()) return;
        expireIfNeeded();
        if(server.getTickCount()%20==0) {
            synchronizeTenantNames();
            if(paymentViewsDirty) {
                try { rebuildCounts(); refreshLoadedRents(); com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded(); paymentViewsDirty=false; }
                catch(RuntimeException retry) { /* The committed ledger remains authoritative; retry next second. */ }
            }
            // Confirm against block states only in loaded chunks, never against missing/unloaded entities.
            for(var r:new ArrayList<>(ledger.regions.values())) {
                Level level=level(r);
                if(level!=null && level.hasChunkAt(pos(r)) && !level.getBlockState(pos(r)).is(BlockRegistry.REGION_PROTECTOR.get())) removeProtector(level,pos(r));
            }
            for(var l:new ArrayList<>(ledger.leases.values())) {
                Level level=level(l);
                if(level!=null && level.hasChunkAt(pos(l)) && !level.getBlockState(pos(l)).is(BlockRegistry.RENT_ACCEPTOR.get())) removeRent(level,pos(l));
            }
            com.ashley.cplots.compat.EconomyPlots.synchronizeLoaded();
        }
    }
}
