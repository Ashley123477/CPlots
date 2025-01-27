package com.ashley.cplots.registry;

import com.ashley.cplots.command.RegionTeamArgument;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;

public class ArgumentTypeRegistry {
    public static void register() {
        ArgumentTypeInfos.registerByClass(
                RegionTeamArgument.class,
                SingletonArgumentInfo.contextFree(RegionTeamArgument::new)
        );
    }
}
