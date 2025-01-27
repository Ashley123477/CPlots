package com.ashley.cplots.command;

import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

public class RegionTeamArgument implements ArgumentType<String> {

    private static final Collection<String> EXAMPLES = Arrays.asList("exampleTeam", "myTeam123");

    private static final DynamicCommandExceptionType ERROR_TEAM_NOT_FOUND = new DynamicCommandExceptionType((teamName) ->
            Component.translatable("team.notFound", teamName)
    );

    public static RegionTeamArgument team() {
        return new RegionTeamArgument();
    }

    public static RegionTeam getTeam(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
        String teamName = context.getArgument(name, String.class);
        RegionTeam team = RegionTeamHelper.getTeam(teamName);

        if (team != null) {
            return team;
        }

        throw ERROR_TEAM_NOT_FOUND.create(teamName);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        return reader.readString();
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        Collection<String> allTeams = new ArrayList<>();

        for (RegionTeam team : RegionTeamsFile.teams) {
            allTeams.add(team.getName());
        }

        return SharedSuggestionProvider.suggest(allTeams, builder);
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}
