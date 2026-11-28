package com.ashley.cplots.api.util.helper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
public class ClientUtils {
    public static void runClient(Runnable runnable) { if (FMLEnvironment.dist == Dist.CLIENT) runnable.run(); }
}
