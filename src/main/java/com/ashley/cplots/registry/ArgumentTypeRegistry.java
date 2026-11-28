package com.ashley.cplots.registry;
import com.ashley.cplots.command.RegionTeamArgument;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
public class ArgumentTypeRegistry {
    private static final DeferredRegister<ArgumentTypeInfo<?, ?>> TYPES = DeferredRegister.create(Registries.COMMAND_ARGUMENT_TYPE, "cplots");
    static {
        TYPES.register("region_team", () -> ArgumentTypeInfos.registerByClass(RegionTeamArgument.class,
                SingletonArgumentInfo.contextFree(RegionTeamArgument::new)));
    }
    public static void register(IEventBus bus) { TYPES.register(bus); }
}
