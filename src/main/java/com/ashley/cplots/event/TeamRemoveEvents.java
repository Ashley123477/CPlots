package com.ashley.cplots.event;

import com.ashley.cplots.main.CPlots;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamManager;
import dev.ftb.mods.ftbteams.data.PartyTeam;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;
import java.util.UUID;

public class TeamRemoveEvents {

        @SubscribeEvent
        public void onWorldTick(TickEvent.LevelTickEvent event) {
            if (event.level.isClientSide()) {
                return;
            }

            // Ensure the event runs ONLY if FTBTeams is NOT loaded
            if (CPlots.isModLoaded("ftbteams")) {
                return;  // Exit early if FTBTeams is present
            }

            // If the game time is a multiple of 20 (every second)
            if (event.level.getGameTime() % 20 == 0) {
                try {
                    Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
                    Method getApiMethod = apiClass.getMethod("api");
                    Object apiInstance = getApiMethod.invoke(null);

                    Method getManagerMethod = apiInstance.getClass().getMethod("getManager");
                    Object manager = getManagerMethod.invoke(apiInstance);

                    if (manager != null) {
                        Method getTeamsMethod = manager.getClass().getMethod("getTeams");
                        Iterable<?> teams = (Iterable<?>) getTeamsMethod.invoke(manager);

                        for (Object team : teams) {
                            Class<?> partyTeamClass = Class.forName("dev.ftb.mods.ftbteams.data.PartyTeam");

                            if (partyTeamClass.isInstance(team)) {
                                Method getMembersMethod = team.getClass().getMethod("getMembers");
                                Iterable<UUID> members = (Iterable<UUID>) getMembersMethod.invoke(team);

                                for (UUID id : members) {
                                    Player player = event.level.getPlayerByUUID(id);

                                    if (player != null) {
                                        // Notify the player that FTBTeams are not supported
                                        player.displayClientMessage(Component.literal(ChatFormatting.RED + "FTBTeams are disabled!"), false);
                                        player.displayClientMessage(Component.literal(ChatFormatting.RED + "Use: /crime team create <teamname>"), false);

                                        Method leaveMethod = team.getClass().getMethod("leave", UUID.class);
                                        leaveMethod.invoke(team, player.getUUID());

                                        break;  // Break after handling the first player
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

