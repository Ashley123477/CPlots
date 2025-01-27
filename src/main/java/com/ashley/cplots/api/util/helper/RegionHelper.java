package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.team.RegionTeam;
import com.calemi.ccore.api.general.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.eventbus.api.Event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class RegionHelper {

    public static final HashMap<BlockPos, RegionProfile> allProfiles = new HashMap<>();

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

        RegionProfile profile = getPrioritizedRegionProfile(location, ruleSetIndex);

        if (player == null || !player.isCreative()) {

            if (profile != null) {

                RentAcceptorBlockEntity rentAcceptor = profile.getRentAcceptor();

                if (player != null && rentAcceptor != null) {

                    RegionTeam team = rentAcceptor.getResidentTeam();

                    if (team != null) {

                        // Allow team members and allies (with specific rule) to bypass prevention rules
                        if (team.isMember(player) || (team.isAlly(player) && ruleSetIndex == 2)) {

                            if (rentAcceptor.regionRuleSetOverride.ruleSets[ruleSetIndex] != RegionRuleSet.RuleOverrideType.OFF) {
                                return rentAcceptor.regionRuleSetOverride.ruleSets[ruleSetIndex] == RegionRuleSet.RuleOverrideType.PREVENT;
                            }
                        }
                    }
                }

                return profile.getRuleSet().ruleSets[ruleSetIndex] == RegionRuleSet.RuleOverrideType.PREVENT;
            }
        }

        return false;
    }

    /**
     * Gets the highest-priority region profile affecting the given location and rule set index.
     * @param location The location to check.
     * @param ruleSetIndex The index of the rule set to prioritize.
     * @return The highest-priority RegionProfile, or null if none affect the location.
     */
    public static RegionProfile getPrioritizedRegionProfile(Location location, int ruleSetIndex) {

        List<RegionProfile> regionProfilesAffectingLocation = new ArrayList<>();

        for (RegionProfile profile : allProfiles.values()) {

            if (profile.getRegion().contains(location.getVector()) || profile.isGlobal()) {
                regionProfilesAffectingLocation.add(profile);
            }
        }

        if (!regionProfilesAffectingLocation.isEmpty()) {

            RegionProfile prioritizedProfile = null;

            for (RegionProfile profile : regionProfilesAffectingLocation) {

                if (profile.getRuleSet().ruleSets[ruleSetIndex] != RegionRuleSet.RuleOverrideType.OFF) {

                    if (prioritizedProfile == null || profile.getPriority() > prioritizedProfile.getPriority()) {
                        prioritizedProfile = profile;
                    }
                }
            }

            return prioritizedProfile;
        }

        return null;
    }
}
