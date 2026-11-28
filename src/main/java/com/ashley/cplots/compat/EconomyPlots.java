package com.ashley.cplots.compat;

import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.packet.PacketAccess;
import com.ashley.cplots.persistence.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.*;

/** CEconomy owns storage; CPlots supplies the current plot tenant and action policy. */
public final class EconomyPlots implements ExternalSecurityProvider {
    private static final Set<BlockEntity> loaded = Collections.newSetFromMap(new IdentityHashMap<>());
    public static void register() {
        ExternalSecurityRegistry.register(ResourceLocation.fromNamespaceAndPath("cplots","tenants"),new EconomyPlots());
    }
    public static void clear() { loaded.clear(); }
    public static boolean preserved(BlockEntity block) {
        return block instanceof BankBlockEntity || block instanceof TradingPostBlockEntity;
    }
    /** Every secured CEconomy block, including cables and gates; reset preservation is separate. */
    public static boolean managed(BlockEntity block) {
        return block instanceof ISecuredBlock && net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE
                .getKey(block.getType()).getNamespace().equals("ceconomy");
    }
    public static final String PROVENANCE = "cplots:security_provenance";
    public static RegionProfile plot(Level level, BlockPos pos) {
        if(level==null || level.isClientSide || !PersistentPlots.active()) return null;
        RegionProfile selected=null;
        for(var p:RegionHelper.allProfiles.values()) {
            if(p.getLevel()!=level || p.getType()==RegionProfile.Type.NONE || (!p.isGlobal() && !p.getRegion().contains(new Location(level,pos).getVector()))) continue;
            if(PersistentPlots.tenant(p)==null) continue;
            if(RegionHelper.precedes(p,selected)) selected=p;
        }
        return selected;
    }
    @Override public SecurityDecision checkAccess(Player player, Level level, BlockPos pos, ISecuredBlock block, SecurityAction action) {
        if(!managed(block instanceof BlockEntity b ? b : null)) return SecurityDecision.PASS;
        // Public customers need USE for both direct trades and the bulk-trade menu.
        // CONFIGURE, BREAK and network access continue through normal tenant security.
        if(block instanceof TradingPostBlockEntity post && action==SecurityAction.USE && player!=null) {
            synchronize(post);
            return SecurityDecision.ALLOW;
        }
        if(level==null || level.isClientSide || !PersistentPlots.active()) return SecurityDecision.PASS;
        if(player==null) return SecurityDecision.DENY;
        int rule=action==SecurityAction.BREAK ? 0 : action==SecurityAction.EXTEND_NETWORK ? 1 : 2;
        if(RegionHelper.handleEventCancellation(null,level,player,new Location(level,pos),rule)) return SecurityDecision.DENY;
        synchronize((BlockEntity)block);
        var profile=plot(level,pos);
        if(profile==null) return SecurityDecision.PASS;
        var lease=PersistentPlots.tenant(profile);
        // Vacancy alone grants no local-security override. Cleared blocks use CEconomy's unlocked fallback.
        if(lease.tenant==null) return SecurityDecision.PASS;
        if(PacketAccess.isAdministrator(player)) return SecurityDecision.ALLOW;
        var team=RegionTeamHelper.getTeam(lease.tenant);
        boolean allowed=team!=null && team.isMember(player) && (action==SecurityAction.USE || team.isOfficer(player));
        return allowed ? SecurityDecision.ALLOW : SecurityDecision.DENY;
    }
    @Override public Optional<String> getSecurityDomain(Level level, BlockPos pos, ISecuredBlock block) {
        if(!managed(block instanceof BlockEntity b ? b : null)) return Optional.empty();
        var profile=plot(level,pos);
        if(profile==null) return Optional.empty();
        var lease=PersistentPlots.tenant(profile);
        if(lease.tenant==null && !lease.securityReleased) return Optional.empty();
        return Optional.of(lease.tenant==null ? "vacant:"+lease.key() : "tenant:"+lease.tenant);
    }
    public static void synchronize(BlockEntity block) {
        if(!managed(block) || block.getLevel()==null || block.getLevel().isClientSide) return;
        loaded.add(block);
        var provenance=block.getPersistentData().getCompound(PROVENANCE);
        String assigned=provenance.getString("assigned");
        if(!assigned.isEmpty() && !assigned.equals(provenance.getString("released"))) {
            // Historical assignments must also release after geometry/link/removal changes.
            UUID assignedId;
            try { assignedId=UUID.fromString(assigned); }
            catch(IllegalArgumentException invalid) { return; } // Preserve malformed/unknown provenance.
            if(PersistentPlots.ledger().endedTenancies.contains(assignedId)) {
                ((ISecuredBlock)block).setSecurityOwner(null,"");
                provenance.putString("released",assigned);
                block.getPersistentData().put(PROVENANCE,provenance); block.setChanged();
            }
        }
        var profile=plot(block.getLevel(),block.getBlockPos());
        if(profile==null) return;
        var lease=PersistentPlots.tenant(profile);
        String tenancy=lease.tenancyId==null ? "" : lease.tenancyId.toString();
        if(lease.tenant==null) {
            if(!lease.securityReleased || tenancy.isEmpty()) return;
            if(lease.key().equals(provenance.getString("lease")) && tenancy.equals(provenance.getString("released"))) return;
            // An actual release also covers blocks that remained unloaded throughout the tenancy.
            ((ISecuredBlock)block).setSecurityOwner(null,"");
            provenance.putString("lease",lease.key()); provenance.putString("released",tenancy);
            block.getPersistentData().put(PROVENANCE,provenance); block.setChanged(); return;
        }
        var team=RegionTeamHelper.getTeam(lease.tenant);
        if(team==null || tenancy.isEmpty()) return;
        UUID owner=team.getOwnerUUID();
        String name=team.getName();
        ISecuredBlock secured=(ISecuredBlock)block;
        if(!Objects.equals(owner,secured.getSecurityProfile().getOwnerID()) || !name.equals(secured.getSecurityProfile().getOwnerName())) secured.setSecurityOwner(owner,name);
        if(!lease.key().equals(provenance.getString("lease")) || !tenancy.equals(provenance.getString("assigned"))
                || !lease.tenant.toString().equals(provenance.getString("tenant"))) {
            provenance.putString("lease",lease.key()); provenance.putString("assigned",tenancy);
            provenance.putString("tenant",lease.tenant.toString());
            block.getPersistentData().put(PROVENANCE,provenance); block.setChanged();
        }
    }
    public static void synchronizeLoaded() {
        for(var block:new ArrayList<>(loaded)) {
            if(block.getLevel()==null || !block.getLevel().hasChunkAt(block.getBlockPos())) { loaded.remove(block); continue; }
            var replacement=block.getLevel().getBlockEntity(block.getBlockPos());
            // Verify current entity identity so replacements cannot retain a stale assignment.
            if(replacement!=block) {
                loaded.remove(block);
                if(managed(replacement)) synchronize(replacement);
            } else synchronize(block);
        }
    }
    @SubscribeEvent public void chunkLoaded(ChunkEvent.Load event) {
        if(event.getLevel().isClientSide() || !(event.getChunk() instanceof LevelChunk chunk)) return;
        chunk.getLevel().getServer().execute(() -> {
            if(!chunk.getLevel().hasChunkAt(chunk.getPos().getWorldPosition())) return;
            for(var block:chunk.getBlockEntities().values()) if(managed(block)) { loaded.add(block); synchronize(block); }
        });
    }
    @SubscribeEvent public void placed(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if(event.getLevel() instanceof Level level && !level.isClientSide) {
            var block=level.getBlockEntity(event.getPos());
            if(managed(block)) {
                // A new block placed after a release was not part of the ended tenancy.
                var profile=plot(level,block.getBlockPos());
                var lease=profile==null ? null : PersistentPlots.tenant(profile);
                if(lease!=null && lease.tenant==null && lease.securityReleased && lease.tenancyId!=null) {
                    var tag=block.getPersistentData().getCompound(PROVENANCE);
                    tag.putString("lease",lease.key()); tag.putString("released",lease.tenancyId.toString());
                    block.getPersistentData().put(PROVENANCE,tag); block.setChanged();
                }
                loaded.add(block); synchronize(block);
            }
        }
    }
    @SubscribeEvent public void chunkUnloaded(ChunkEvent.Unload event) {
        loaded.removeIf(block -> block.getLevel()==event.getLevel() && new net.minecraft.world.level.ChunkPos(block.getBlockPos()).equals(event.getChunk().getPos()));
    }
}
