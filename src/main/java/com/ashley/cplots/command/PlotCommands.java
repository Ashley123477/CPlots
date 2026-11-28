package com.ashley.cplots.command;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.text.DecimalFormat;

public class PlotCommands {

    public static ArgumentBuilder<CommandSourceStack, ?> plots() {

        return Commands.literal("plots")
                .then(Commands.literal("reload").requires(PlotCommands::administrator).executes(ctx -> {
                    com.ashley.cplots.file.PlotsFile.reload(ctx.getSource().getServer(), message -> ctx.getSource().sendSuccess(() -> Component.literal(message), false));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(maintenance())
                .then(recover())
                .then(rent());
    }

    private static ArgumentBuilder<CommandSourceStack, ?> recover() {
        return Commands.literal("recover").requires(PlotCommands::administrator)
                .then(Commands.argument("dimension",net.minecraft.commands.arguments.DimensionArgument.dimension())
                .then(Commands.argument("protector",net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(ctx -> {
                    var level=net.minecraft.commands.arguments.DimensionArgument.getDimension(ctx,"dimension");
                    var pos=net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx,"protector");
                    if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof com.ashley.cplots.block.entity.RegionProtectorBlockEntity block)) {
                        ctx.getSource().sendFailure(Component.literal("Load the Region Protector's chunk before recovery.")); return 0;
                    }
                    if (!block.recoverPlot(level)) { ctx.getSource().sendFailure(Component.literal(block.getPlotFailure())); return 0; }
                    ctx.getSource().sendSuccess(() -> Component.literal("Recovered original plot blocks and inventories. Entities and tenancy were unchanged."),true);
                    return Command.SINGLE_SUCCESS;
                })));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> rent() {

        return Commands.literal("rent")
                .then(plotRentGet())
                .then(plotRentAdd())
                .then(plotRentAddAt());
    }

    private static ArgumentBuilder<CommandSourceStack, ?> plotRentGet() {
        return Commands.literal("get").executes(ctx -> {
            var player=ctx.getSource().getPlayerOrException();
            var team=com.ashley.cplots.api.util.helper.RegionTeamHelper.getTeam(player);
            com.ashley.cplots.persistence.PersistentPlots.expire();
            if(team!=null) for(var l:com.ashley.cplots.persistence.PersistentPlots.ledger().leases.values()) {
                if(!team.getId().equals(l.tenant)) continue;
                long remaining=Math.max(0,l.expires-com.ashley.cplots.persistence.PersistentPlots.now());
                player.displayClientMessage(Component.literal(l.type+" "+l.dimension+" "+l.x+", "+l.y+", "+l.z+" ("+l.fileKey+"): "+remaining+" seconds remaining"),false);
            }
            return Command.SINGLE_SUCCESS;
        });
    }
    private static boolean administrator(CommandSourceStack source) {
        return source.hasPermission(2) && (!(source.getEntity() instanceof Player player) || com.ashley.cplots.packet.PacketAccess.isAdministrator(player));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> maintenance() {
        return Commands.literal("maintenance").requires(PlotCommands::administrator)
                .then(Commands.literal("pause").executes(ctx -> {
                    boolean changed=com.ashley.cplots.persistence.PersistentPlots.pause(true);
                    ctx.getSource().sendSuccess(() -> Component.literal(changed ? "Rent and automatic reset clocks paused in all dimensions." : "Maintenance is already paused."),true);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("resume").executes(ctx -> {
                    boolean changed=com.ashley.cplots.persistence.PersistentPlots.pause(false);
                    ctx.getSource().sendSuccess(() -> Component.literal(changed ? "Rent and automatic reset clocks resumed in all dimensions." : "Maintenance is already resumed."),true);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(com.ashley.cplots.persistence.PersistentPlots.ledger().paused ? "Maintenance: paused" : "Maintenance: running"),false);
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> plotRentAdd() {
        return Commands.literal("add").requires(PlotCommands::administrator)
                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, Integer.MAX_VALUE)).executes(ctx -> {
                    int count=com.ashley.cplots.persistence.PersistentPlots.addTime(null,IntegerArgumentType.getInteger(ctx,"minutes"));
                    ctx.getSource().sendSuccess(() -> Component.literal("Added rent time to " + count + " occupied plots across all dimensions."),true);
                    return count;
                }));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> plotRentAddAt() {
        return Commands.literal("addat").requires(PlotCommands::administrator)
                .then(Commands.argument("dimension",net.minecraft.commands.arguments.DimensionArgument.dimension())
                .then(Commands.argument("acceptor",net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                .then(Commands.argument("minutes",IntegerArgumentType.integer(1,Integer.MAX_VALUE)).executes(ctx -> {
                    var level=net.minecraft.commands.arguments.DimensionArgument.getDimension(ctx,"dimension");
                    var pos=net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx,"acceptor");
                    int count=com.ashley.cplots.persistence.PersistentPlots.addTime(com.ashley.cplots.persistence.PersistentPlots.key(level,pos),IntegerArgumentType.getInteger(ctx,"minutes"));
                    ctx.getSource().sendSuccess(() -> Component.literal(count==0 ? "No occupied plot at that rent acceptor position." : "Added rent time to the selected plot."),true);
                    return count;
                }))));
    }
}
