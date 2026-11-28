package com.ashley.cplots.registry;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

public class DamageSourceRegistry {

    // Custom damage type resource location
    public static final ResourceLocation COMBAT_LOG_ID = ResourceLocation.fromNamespaceAndPath("cplots", "combat_log");

    public static DamageSource COMBAT_LOG;

    public static void registerDamageSources(MinecraftServer server) {
        // Get the registry access from the server instance
        Holder<DamageType> combatLogType = server.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, COMBAT_LOG_ID));

        // Create the damage source
        COMBAT_LOG = new DamageSource(combatLogType);
    }
}
