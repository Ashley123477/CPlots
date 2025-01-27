package com.ashley.cplots.event;

import com.ashley.cplots.file.PlayerDataFile;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.cplots.team.RegionTeamMember;
import com.mojang.authlib.GameProfile;
import dev.ftb.mods.ftbteams.FTBTeamsAPIImpl;
import dev.ftb.mods.ftbteams.FTBTeamsCommon;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamManager;
import dev.ftb.mods.ftbteams.api.event.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.UUID;

public class FTBTeamsEventListener {

    // Register event listeners for team-related events
    public static void registerEvents() {
        TeamEvent.CREATED.register(FTBTeamsEventListener::onTeamCreated);
        TeamEvent.DELETED.register(event -> onTeamDeleted(event.getTeam()));
        TeamEvent.PLAYER_JOINED_PARTY.register(FTBTeamsEventListener::onPlayerJoined);
        TeamEvent.PLAYER_LEFT_PARTY.register(FTBTeamsEventListener::onPlayerLeft);
        TeamAllyEvent.ADD_ALLY.register(FTBTeamsEventListener::onAllyAdded);
        TeamAllyEvent.REMOVE_ALLY.register(FTBTeamsEventListener::onAllyRemoved);
        TeamEvent.OWNERSHIP_TRANSFERRED.register(FTBTeamsEventListener::onOwnershipTransferred);
    }

    // Handle the creation of an FTBTeams team and sync it with RegionTeam system
    private static void onTeamCreated(TeamCreatedEvent event) {
        Team ftbTeam = event.getTeam();
        UUID teamID = ftbTeam.getId();
        String teamName = ftbTeam.getShortName();

        // Check if FTBTeams manager is loaded
        if (FTBTeamsAPI.api().isManagerLoaded()) {
            TeamManager manager = FTBTeamsAPI.api().getManager();
            MinecraftServer server = manager.getServer();

            // Ensure the server is available
            if (server == null) {
                System.out.println("[ERROR] Unable to get Minecraft server instance.");
                return;
            }

            // If the RegionTeam doesn't already exist, create it
            if (RegionTeamsFile.teams.stream().noneMatch(t -> t.getId().equals(teamID))) {
                // Get the admin player (creator of the FTBTeams team)
                ServerPlayer adminPlayer = server.getPlayerList().getPlayer(ftbTeam.getOwner());
                if (adminPlayer != null) {
                    // Create RegionTeam and add the admin as the owner
                    RegionTeam regionTeam = RegionTeam.create(teamName, adminPlayer, ftbTeam.getId());

                    // Add all members of the FTBTeams team to the RegionTeam
                    for (UUID memberID : ftbTeam.getMembers()) {
                        ServerPlayer player = server.getPlayerList().getPlayer(memberID);

                        // If player is online, add them to the RegionTeam
                        if (player != null) {
                            regionTeam.addMember(player);
                        } else {
                            // Create a RegionTeamMember with only the UUID for offline players
                            RegionTeamMember offlineMember = new RegionTeamMember(memberID);
                            regionTeam.getMembers().add(offlineMember);  // Add directly to the list
                        }
                    }

                    // Save the newly created RegionTeam after FTBTeams is synced
                    RegionTeamsFile.save();
                    System.out.println("[DEBUG] FTB team created and synced: " + teamName);
                } else {
                    // If the admin player is not online, handle it gracefully
                    System.out.println("[ERROR] Admin player not found for team creation.");
                }
            } else {
                System.out.println("[DEBUG] Team " + teamName + " already exists. Skipping creation.");
            }
        } else {
            System.out.println("[ERROR] FTBTeams manager is not loaded!");
        }
    }



    // Handle when an FTBTeams team is deleted, removing the corresponding RegionTeam
    private static void onTeamDeleted(Team team) {
        UUID teamID = team.getId();
        System.out.println("[DEBUG] Deleting team with ID: " + teamID);

        // Find the corresponding RegionTeam
        RegionTeam regionTeam = RegionTeamsFile.teams.stream()
                .filter(t -> t.getId().equals(teamID))  // Ensure correct matching logic
                .findFirst()
                .orElse(null);

        if (regionTeam != null) {
            // Remove the team from the list
            RegionTeamsFile.teams.remove(regionTeam);
            RegionTeamsFile.save();  // Save the updated file
            System.out.println("[DEBUG] FTB team deleted and removed from RegionTeams: " + team.getShortName());
        } else {
            System.out.println("[DEBUG] No matching RegionTeam found for team ID: " + teamID);
        }
    }




    // Handle when a player joins an FTBTeams party and add them to the corresponding RegionTeam
    private static void onPlayerJoined(PlayerJoinedPartyTeamEvent event) {
        ServerPlayer player = event.getPlayer();
        UUID teamID = event.getTeam().getId();
        RegionTeam regionTeam = RegionTeamsFile.teams.stream()
                .filter(t -> t.getId().equals(teamID))
                .findFirst()
                .orElse(null);

        if (regionTeam != null) {
            regionTeam.addMember(player);
            RegionTeamsFile.save();
            System.out.println("[DEBUG] Player " + player.getName().getString() + " joined FTB team " + event.getTeam().getShortName());
        }
    }

    // Handle when a player leaves an FTBTeams party and remove them from the corresponding RegionTeam
    private static void onPlayerLeft(PlayerLeftPartyTeamEvent event) {
        UUID playerID = event.getPlayerId();
        UUID teamID = event.getTeam().getId();
        RegionTeam regionTeam = RegionTeamsFile.teams.stream()
                .filter(t -> t.getId().equals(teamID))
                .findFirst()
                .orElse(null);

        if (regionTeam != null) {
            regionTeam.removeMember(playerID);
            RegionTeamsFile.save();
            System.out.println("[DEBUG] Player " + playerID + " left FTB team " + event.getTeam().getShortName());
        }
    }

    //Handles Adding an Ally
    private static void onAllyAdded(TeamAllyEvent event) {
        List<ServerPlayer> players = event.getPlayers().stream()
                .map(profile -> {
                    // Handle both single-player and multi-player scenarios
                    MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
                    if (server != null) {
                        return server.getPlayerList().getPlayer(profile.getId());
                    }
                    return null;
                })
                .filter(player -> player != null)
                .toList();

        if (players.isEmpty()) {
            return;  // No players found for ally addition
        }

        RegionTeam regionTeam = getRegionTeam(event.getTeam().getId());

        if (regionTeam != null) {
            for (ServerPlayer player : players) {
                regionTeam.ally(player);
                System.out.println("[DEBUG] Player " + player.getName().getString() + " added as ally to " + regionTeam.getName());
            }

            RegionTeamsFile.save();
        }
    }

    // Handle Removing an ally
    private static void onAllyRemoved(TeamAllyEvent event) {
        List<ServerPlayer> players = event.getPlayers().stream()
                .map(profile -> {
                    // Handle both single-player and multi-player scenarios
                    MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
                    if (server != null) {
                        return server.getPlayerList().getPlayer(profile.getId());
                    }
                    return null;
                })
                .filter(player -> player != null)
                .toList();

        if (players.isEmpty()) {
            return;  // No players found for ally removal
        }

        RegionTeam regionTeam = getRegionTeam(event.getTeam().getId());

        if (regionTeam != null) {
            for (ServerPlayer player : players) {
                regionTeam.disally(player.getName().getString());
                System.out.println("[DEBUG] Player " + player.getName().getString() + " removed from allies of " + regionTeam.getName());
            }

            RegionTeamsFile.save();
        }
    }

    // Handle ownership transfer
    private static void onOwnershipTransferred(PlayerTransferredTeamOwnershipEvent event) {
        Team ftbTeam = event.getTeam();
        UUID teamID = ftbTeam.getId();

        // Find the corresponding RegionTeam
        RegionTeam regionTeam = RegionTeamsFile.teams.stream()
                .filter(t -> t.getId().equals(teamID))
                .findFirst()
                .orElse(null);

        if (regionTeam != null) {
            if (event.getTo() != null) {
                // Online transfer, update the owner
                ServerPlayer newOwnerPlayer = event.getTo();
                regionTeam.changeOwner(newOwnerPlayer);  // Update the owner in the RegionTeam
                System.out.println("[DEBUG] Ownership transferred to: " + newOwnerPlayer.getName().getString());
            } else if (event.getToProfile() != null) {
                // Offline transfer, handle by profile
                GameProfile newOwnerProfile = event.getToProfile();
                // Assuming you have a way to get a ServerPlayer by GameProfile
                MinecraftServer server = event.getFrom().getServer();  // Get the server from the 'from' player

                if (server != null) {
                    ServerPlayer newOwnerPlayer = server.getPlayerList().getPlayer(newOwnerProfile.getId());
                    if (newOwnerPlayer != null) {
                        regionTeam.changeOwner(newOwnerPlayer);  // Update the owner in the RegionTeam
                        System.out.println("[DEBUG] Ownership transferred to offline player: " + newOwnerProfile.getName());
                    } else {
                        System.out.println("[ERROR] New owner player not found for offline transfer!");
                    }
                } else {
                    System.out.println("[ERROR] Server not found for offline transfer!");
                }
            }

            RegionTeamsFile.save();  // Save the updated RegionTeam after ownership transfer
        } else {
            System.out.println("[ERROR] No matching RegionTeam found for FTB team ID: " + teamID);
        }
    }


    // Sync the existing FTBTeams with the RegionTeam system
    public static void syncExistingTeams() {
        if (FTBTeamsAPI.api().isManagerLoaded()) {
            TeamManager manager = FTBTeamsAPI.api().getManager();

            System.out.println("[DEBUG] Syncing existing FTB teams...");

            for (Team ftbTeam : manager.getTeams()) {
                UUID teamID = ftbTeam.getId();
                String teamName = ftbTeam.getShortName();

                // Skip non-party teams (i.e., solo teams)
                if (!ftbTeam.isPartyTeam()) {
                    System.out.println("[DEBUG] Skipping solo team: " + teamName);
                    continue;
                }

                System.out.println("[DEBUG] Checking if RegionTeam exists for FTB party team: " + teamName);

                if (!RegionTeamsFile.containsTeam(teamID)) {
                    System.out.println("[DEBUG] RegionTeam not found, creating new RegionTeam for: " + teamName);

                    RegionTeam regionTeam = RegionTeam.create(teamName, null, teamID);
                    MinecraftServer server = manager.getServer();
                    UUID ownerID = ftbTeam.getOwner();

                    for (UUID memberID : ftbTeam.getMembers()) {
                        if (regionTeam.getMembers().stream().noneMatch(m -> m.getID().equals(memberID))) {
                            ServerPlayer player = server.getPlayerList().getPlayer(memberID);
                            RegionTeamMember member;

                            if (player != null) {
                                member = regionTeam.addMember(player);
                            } else {
                                System.out.println("[DEBUG] Adding offline member: " + memberID);
                                String playerName = PlayerDataFile.getPlayerNameByUUID(memberID);
                                PlayerDataFile.addOrUpdatePlayerData(memberID, playerName);
                                member = new RegionTeamMember(memberID);
                                member.setName(playerName);
                                regionTeam.getMembers().add(member);
                            }

                            if (memberID.equals(ownerID) && member != null) {
                                member.setOwnerStatus(true);
                            }
                        }
                    }

                    RegionTeamsFile.teams.add(regionTeam);
                    System.out.println("[DEBUG] Added RegionTeam: " + regionTeam.getName());
                    RegionTeamsFile.save();
                    System.out.println("[DEBUG] Synced existing FTB team: " + teamName);
                } else {
                    System.out.println("[DEBUG] Team " + teamName + " already exists. Skipping.");
                }
            }
        } else {
            System.out.println("[ERROR] FTBTeams manager is not loaded!");
        }
    }






    /**
     * Checks if the given FTB team is an auto-generated solo team (i.e. player's own team).
     * This filters out teams with names matching "PlayerName#UUID".
     *
     * @param ftbTeam The FTB team to check.
     * @return True if it's a solo team, otherwise false.
     */
    private static boolean isSoloTeam(Team ftbTeam) {
        UUID teamID = ftbTeam.getId();
        String teamName = ftbTeam.getShortName();

        // Check if the team has only one member
        if (ftbTeam.getMembers().size() == 1) {
            UUID ownerUUID = ftbTeam.getOwner();

            // If the only member is the owner and name follows "PlayerName#UUID" pattern
            if (ftbTeam.getMembers().contains(ownerUUID) && teamName.matches("^[A-Za-z0-9_]+#[0-9a-fA-F\\-]{36}$")) {
                System.out.println("[DEBUG] Solo team detected: " + teamName);
                return true;
            }
        }

        return false;
    }





    private static boolean hasSyncedTeams = false;

    @SubscribeEvent
    public static void onWorldLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel) {
            if (!hasSyncedTeams) {
                System.out.println("[DEBUG] Syncing FTB teams after world load.");

                if (FTBTeamsAPI.api().isManagerLoaded()) {
                    FTBTeamsEventListener.syncExistingTeams();
                    hasSyncedTeams = true;
                }
            } else {
                System.out.println("[DEBUG] FTB teams already synced. Skipping sync.");
            }
        }
    }


    @SubscribeEvent
    public static void onWorldUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel) {
            hasSyncedTeams = false;  // Reset flag when world is unloaded
        }
    }


    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        ServerPlayer player = (ServerPlayer) event.getEntity();  // Get the player who just logged in
        UUID playerID = player.getUUID();

        // Add or update player data in the file
        PlayerDataFile.addOrUpdatePlayerData(playerID, player.getName().getString());
        System.out.println("[DEBUG] Player " + player.getName().getString() + " logged in with UUID " + playerID);

        // Loop through all RegionTeams and update the player name if they are found
        for (RegionTeam team : RegionTeamsFile.teams) {
            for (RegionTeamMember member : team.getMembers()) {
                if (member.getID().equals(playerID) && member.getName().equals("Unknown Player")) {
                    member.setName(player.getName().getString());  // Set the name of the player
                    System.out.println("[DEBUG] Updated name for offline player: " + player.getName().getString());
                }
            }
        }

        RegionTeamsFile.save();  // Save after updating names
    }



    // Helper method to get the corresponding RegionTeam
    private static RegionTeam getRegionTeam(UUID teamID) {
        return RegionTeamsFile.teams.stream()
                .filter(t -> t.getId().equals(teamID))
                .findFirst()
                .orElse(null);
    }
}
