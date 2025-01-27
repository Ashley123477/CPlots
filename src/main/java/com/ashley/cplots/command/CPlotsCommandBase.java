package com.ashley.cplots.command;

import com.ashley.cplots.file.*;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.team.RegionTeam;
import com.ashley.cplots.team.RegionTeamMember;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public class CPlotsCommandBase {

    /**
     * Registers all the commands.
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {

        LiteralArgumentBuilder<CommandSourceStack> plotCommand = Commands.literal("cplots")
                .then(reload())
                .then(PlotCommands.plots());

        // Only register TeamCommands if FTBTeams is NOT loaded
        if (!CPlots.isModLoaded("ftbteams")) {
            plotCommand.then(TeamCommands.team());
        }

        dispatcher.register(plotCommand);
    }

    private static ArgumentBuilder<CommandSourceStack, ?> reload() {

        return Commands.literal("reload").requires((player) -> player.hasPermission(3)).executes(ctx -> {

            Player player = ctx.getSource().getPlayerOrException();

            RentAcceptorTypesFile.init();
            PlotsFile.init();
            RegionTeamsFile.init();
            PlotBlockPlaceLimitFile.init();
            DirtyFile.markDirty();

            for (RegionTeam team : RegionTeamsFile.teams) {
                for (RegionTeamMember member : team.getMembers()) {
                    member.refreshName(player.level());
                }
            }

            sendSuccess(player, "Reload Complete!");

            return Command.SINGLE_SUCCESS;
        });
    }

    public static void sendSuccess(Player player, String msg) {
        player.sendSystemMessage(Component.literal(ChatFormatting.GREEN + msg));
    }

    public static void sendWarning(Player player, String msg) {
        player.sendSystemMessage(Component.literal(ChatFormatting.YELLOW + msg));
    }

    public static void sendError(Player player, String msg) {
        player.sendSystemMessage(Component.literal(ChatFormatting.RED + msg));
    }
}
