package com.ashley.cplots.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class CPlotsConfig {

    public static final ModConfigSpec COMMON_SPEC;
    public static final Common COMMON;
    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        COMMON = new Common(builder);
        COMMON_SPEC = builder.build();
        ModConfigSpec.Builder clientBuilder = new ModConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();
    }

    public static class Client {
        public final ModConfigSpec.BooleanValue showPlotBoundaries;
        public final ModConfigSpec.IntValue boundaryDistance;
        Client(ModConfigSpec.Builder builder) {
            builder.push("Plot Boundaries");
            showPlotBoundaries = builder.comment("Show plot boundaries when F3+B hitboxes are enabled.")
                    .define("showPlotBoundaries", true);
            boundaryDistance = builder.comment("Distance in chunks to the region bounds. 0 = Match render distance.",
                    "Positive values are capped at the current render distance. No chunks are loaded for this overlay.")
                    .defineInRange("boundaryDistance", 0, 0, 32);
            builder.pop();
        }
    }

    public static class Common {
        public final ModConfigSpec.IntValue mineResetTime; // Reset time in seconds
        public final ModConfigSpec.IntValue lowFillWarningTime; // Quick reset time in seconds
        public final ModConfigSpec.IntValue lowFillThreshold; // Low fill percentage
        public final ModConfigSpec.IntValue maximumPlotSaveVolume; // Maximum plot save volume
        public final ModConfigSpec.BooleanValue enableSuffocationCancel;
        public final ModConfigSpec.BooleanValue enableNightVisionEffect;
        public final ModConfigSpec.BooleanValue enablePVPLoggingDeath;
        public final ModConfigSpec.BooleanValue containPlotFluids;

        public final ModConfigSpec.BooleanValue plotSheetEnabled, plotSheetLoadOnStartup, plotSheetApi;
        public final ModConfigSpec.ConfigValue<String> plotSheetId, plotSheetTab, plotSheetCsvUrl, plotSheetCredentialsFile;
        public Common(ModConfigSpec.Builder builder) {
            builder.push("Plot Definitions");
            plotSheetEnabled = builder.comment("Enable remote Sheets loading; false reloads local Plots.json.").define("plotSheetEnabled", false);
            plotSheetLoadOnStartup = builder.define("plotSheetLoadOnStartup", false);
            plotSheetApi = builder.comment("Use service-account Sheets API instead of public CSV.").define("plotSheetApi", false);
            plotSheetId = builder.define("plotSheetId", "");
            plotSheetTab = builder.define("plotSheetTab", "");
            plotSheetCsvUrl = builder.define("plotSheetCsvUrl", "");
            plotSheetCredentialsFile = builder.comment("Server-owned service-account JSON path; never distributed to clients.").define("plotSheetCredentialsFile", "");
            builder.pop();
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
            containPlotFluids = builder.comment("Prevent fluid flow across bounded residential/commercial plot borders, including downward flow.")
                    .define("containPlotFluids", true);

            maximumPlotSaveVolume = builder
                    .comment("Maximum Plot Save Volume")
                    .defineInRange("maximumPlotSaveVolume", 1000000, 0, Integer.MAX_VALUE);

            enablePVPLoggingDeath = builder
                    .comment("PVP Logging results in death")
                    .define("enablePVPLoggingDeath", true);

            builder.pop();
        }
    }
}

