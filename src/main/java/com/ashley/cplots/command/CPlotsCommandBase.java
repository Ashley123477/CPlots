package com.ashley.cplots.command;

import com.ashley.cplots.file.PlotsFile;
import com.ashley.cplots.main.CPlots;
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

        return Commands.literal("reload").requires(source -> source.hasPermission(2)
                && source.getEntity() instanceof Player player && com.ashley.cplots.packet.PacketAccess.isAdministrator(player)).executes(ctx -> {

            Player player = ctx.getSource().getPlayerOrException();

            java.util.List<String> messages = new java.util.ArrayList<>();
            boolean reloaded = PlotsFile.reloadConfiguration(messages::add);
            messages.forEach(message -> { if (reloaded) sendSuccess(player, message); else sendError(player, message); });
            return reloaded ? Command.SINGLE_SUCCESS : 0;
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
