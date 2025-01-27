package com.ashley.cplots.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class CPlotsConfig {

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        COMMON = new Common(builder);
        COMMON_SPEC = builder.build();
    }

    public static class Common {
        public final ForgeConfigSpec.IntValue mineResetTime; // Reset time in seconds
        public final ForgeConfigSpec.IntValue lowFillWarningTime; // Quick reset time in seconds
        public final ForgeConfigSpec.IntValue lowFillThreshold; // Low fill percentage
        public final ForgeConfigSpec.IntValue maximumPlotSaveVolume; // Maximum plot save volume
        public final ForgeConfigSpec.IntValue combatLogTimeTicks; // Combat log time in ticks
        public final ForgeConfigSpec.BooleanValue enableSuffocationCancel;
        public final ForgeConfigSpec.BooleanValue enableNightVisionEffect;
        public final ForgeConfigSpec.BooleanValue enablePVPLoggingDeath;

        public Common(ForgeConfigSpec.Builder builder) {
            builder.push("Mine Generator Config");

            enableSuffocationCancel = builder
                    .comment("Enable or disable suffocation cancellation in Mine Generator regions.")
                    .define("enableSuffocationCancel", true);

            enableNightVisionEffect = builder
                    .comment("Enable or disable night vision effect in Mine Generator regions.")
                    .define("enableNightVisionEffect", true);

            mineResetTime = builder
                    .comment("Time (in seconds) for the mine to reset completely.")
                    .defineInRange("mineResetTime", 900, 10, Integer.MAX_VALUE); // Default: 15 minutes

            lowFillWarningTime = builder
                    .comment("Time (in seconds) for a quick reset when the mine is almost empty.")
                    .defineInRange("lowFillWarningTime", 15, 1, Integer.MAX_VALUE); // Default: 15 seconds

            lowFillThreshold = builder
                    .comment("Low fill threshold as a percentage (e.g., 10 for 10%).")
                    .defineInRange("lowFillThreshold", 10, 1, 100); // Default: 10%

            builder.pop();

            builder.push("Server");

            maximumPlotSaveVolume = builder
                    .comment("Maximum Plot Save Volume")
                    .defineInRange("maximumPlotSaveVolume", 1000000, 0, Integer.MAX_VALUE);

            enablePVPLoggingDeath = builder
                    .comment("PVP Logging results in death")
                    .define("enablePVPLoggingDeath", true);

            combatLogTimeTicks = builder
                    .comment("Combat Log Time in Ticks")
                    .defineInRange("combatLogTimeTicks", 30 * 20, 0, Integer.MAX_VALUE);

            builder.pop();
        }
    }
}
