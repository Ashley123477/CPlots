package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;

import java.util.HashMap;

public class RegionHelper {

    public record RegionKey(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, BlockPos pos) { }
    // Concurrent: in singleplayer the client thread can read this while the server thread edits it.
    public static final java.util.Map<RegionKey, RegionProfile> allProfiles = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Handles the cancellation of events based on region rules and player permissions.
     * @param event The event to handle.
     * @param level The level the event is in.
     * @param player The player involved in the event (can be null).
     * @param location The location where the event occurred.
     * @param ruleSetIndex The index of the rule set to check.
     * @return True if the event should be cancelled, false otherwise.
     */
    public static boolean handleEventCancellation(Event event, LevelAccessor level, Player player, Location location, int ruleSetIndex) {
        if (com.ashley.cplots.packet.PacketAccess.isAdministrator(player) && ruleSetIndex != 5) return false;
        return resolveRule(location, player, ruleSetIndex) == RegionRuleSet.RuleOverrideType.PREVENT;
    }

    public static RegionRuleSet.RuleOverrideType resolveRule(Location location, Player player, int index) {
        if (location == null || location.getLevel() == null || index < 0 || index >= 6) return RegionRuleSet.RuleOverrideType.OFF;
        RegionRuleSet.RuleOverrideType result = RegionRuleSet.RuleOverrideType.OFF;
        int priority = Integer.MIN_VALUE;
        for (RegionProfile profile : allProfiles.values()) {
            if (profile.getLevel() != location.getLevel() || (!profile.isGlobal() && !profile.getRegion().contains(location.getVector()))) continue;
            var rule = profile.getRuleSet().ruleSets[index];
            var lease = com.ashley.cplots.persistence.PersistentPlots.tenant(profile);
            RegionTeam team = lease == null ? profile.getRentAcceptor() == null ? null : profile.getRentAcceptor().getResidentTeam() : RegionTeamHelper.getTeam(lease.tenant);
            if (player != null && team != null && (team.isMember(player) || index == 2 && team.isAlly(player))) {
                var override = lease == null ? profile.getRentAcceptor().regionRuleSetOverride.ruleSets[index] : RegionRuleSet.RuleOverrideType.fromIndex(lease.overrides[index]);
                if (override != RegionRuleSet.RuleOverrideType.OFF) rule = override;
            }
            if (rule != RegionRuleSet.RuleOverrideType.OFF && (profile.getPriority() > priority || profile.getPriority() == priority && rule == RegionRuleSet.RuleOverrideType.PREVENT)) {
                result = rule; priority = profile.getPriority();
            }
        }
        return result;
    }

    public static boolean allowsPvp(Player attacker, net.minecraft.world.entity.Entity victim) {
        return com.ashley.cplots.persistence.PlotLedger.pvpAllowed(
                resolveRule(new Location(attacker), attacker, 5).getIndex(),
                resolveRule(new Location(victim), victim instanceof Player p ? p : null, 5).getIndex());
    }
    /** Shared plot ordering: highest priority, then the smallest persistent dimension/coordinate key. */
    public static boolean precedes(RegionProfile candidate, RegionProfile selected) {
        return selected == null || candidate.getPriority() > selected.getPriority()
                || candidate.getPriority() == selected.getPriority()
                && com.ashley.cplots.persistence.PersistentPlots.key(candidate.getLevel(), candidate.getOrigin().getBlockPos())
                .compareTo(com.ashley.cplots.persistence.PersistentPlots.key(selected.getLevel(), selected.getOrigin().getBlockPos())) < 0;
    }
    /**
     * Gets the highest-priority region profile affecting the given location and rule set index.
     * @param location The location to check.
     * @param ruleSetIndex The index of the rule set to prioritize.
     * @return The highest-priority RegionProfile, or null if none affect the location.
     */
    public static RegionProfile getPrioritizedRegionProfile(Location location, int ruleSetIndex) {

        if (location == null || location.getLevel() == null || ruleSetIndex < 0 || ruleSetIndex >= 6) return null;

        RegionProfile selected = null;
        for (RegionProfile profile : allProfiles.values()) {
            if (profile.getLevel() == location.getLevel()
                    && (profile.isGlobal() || profile.getRegion().contains(location.getVector()))
                    && profile.getRuleSet().ruleSets[ruleSetIndex] != RegionRuleSet.RuleOverrideType.OFF
                    && precedes(profile, selected)) selected = profile;
        }
        return selected;
    }
}
