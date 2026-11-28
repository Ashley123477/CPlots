package com.ashley.cplots.file;

import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.plots.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class PlotsFile {
    public static volatile Map<String, PlotEntry> list = Map.of();
    public static long revision;
    private static PlotDefinitionStore store;
    private static ExecutorService executor;
    private static volatile long session;
    private static final Object lifecycle = new Object();
    private static boolean busy;
    private static final PlotSheetClient.Settings EMPTY = new PlotSheetClient.Settings("", "", "", false, "");
    private static final Path LOCAL = Path.of(CPlotsRef.CONFIG_DIR).resolve("Plots.json");

    public static void init() {
        stop();
        store = new PlotDefinitionStore(LOCAL.resolveSibling("Plots.last-valid.json"));
        // A new server session must not inherit definitions if all of its startup sources fail.
        // Explicit reload failures still preserve the active snapshot through their separate path.
        publish(Map.of());
        executor = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "CPlots definition I/O"); t.setDaemon(true); return t; });
        Set<String> types = Set.copyOf(RentAcceptorTypesFile.list.keySet());
        try {
            if (CPlotsConfig.COMMON.plotSheetEnabled.get() && Files.exists(LOCAL.resolveSibling("Plots.last-valid.json"))) {
                try { publish(store.recover(types)); return; } catch (Exception ignored) { CPlots.LOGGER.warn("CPlots last-valid cache unavailable; trying local definitions"); }
            }
            if (!Files.exists(LOCAL)) {
                Files.createDirectories(LOCAL.getParent());
                Files.writeString(LOCAL, "{\"bilbo_motel_room\":{\"rentType\":\"Residential\",\"rentTimeHours\":8,\"rentCost\":100,\"autoReset\":true,\"resetTimeSeconds\":10},\"bilbo_motel_room_max\":{\"rentType\":\"Residential\",\"rentTimeHours\":24,\"rentCost\":1000,\"autoReset\":true,\"resetTimeSeconds\":10}}");
            }
            publish(store.prepare(PlotDocument.local(PlotDefinitionStore.read(LOCAL)), types));
        } catch (Exception failure) {
            try { publish(store.recover(types)); CPlots.LOGGER.warn("CPlots recovered last-valid plot definitions"); }
            catch (Exception ignored) { CPlots.LOGGER.error("CPlots has no valid plot definitions; existing acceptor state retained"); }
        }
    }
    private static void publish(Map<String, PlotEntry> entries) { store.publish(entries); list = entries; revision++; }
    public static void stop() { synchronized (lifecycle) { session++; busy = false; if (executor != null) executor.shutdownNow(); PlotSheetClient.clearAuthentication(); } }
    public static void startup(MinecraftServer server) {
        if (CPlotsConfig.COMMON.plotSheetEnabled.get() && CPlotsConfig.COMMON.plotSheetLoadOnStartup.get()) reload(server, message -> CPlots.LOGGER.info(message));
    }
    /** Server-thread configuration transaction. Startup recovery remains separate from explicit reload validation. */
    public static boolean reloadConfiguration(Consumer<String> reply) {
        String stage = "rent type configuration";
        synchronized (lifecycle) {
            try {
                var types = RentAcceptorTypesFile.readCandidate();
                stage = "block placement limits";
                var limits = PlotBlockPlaceLimitFile.readCandidate();
                stage = "plot definitions or their cache";
                var candidateStore = new PlotDefinitionStore(LOCAL.resolveSibling("Plots.last-valid.json"));
                boolean cached = CPlotsConfig.COMMON.plotSheetEnabled.get()
                        && Files.exists(LOCAL.resolveSibling("Plots.last-valid.json"));
                // A general reload keeps remote mode's cached snapshot; /cplots plots reload fetches fresh data.
                var entries = cached ? candidateStore.recover(types.keySet())
                        : candidateStore.prepare(PlotDocument.local(PlotDefinitionStore.read(LOCAL)), types.keySet());
                // All validation and fallible cache I/O have succeeded. Invalidate old async completions
                // before publishing the related maps together on the server thread.
                stop();
                store = candidateStore;
                executor = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "CPlots definition I/O"); t.setDaemon(true); return t; });
                RentAcceptorTypesFile.list = types;
                PlotBlockPlaceLimitFile.list = limits;
                publish(entries); // Revision also refreshes vacant/reset acceptors; no world-ownership reload or Dirty-file write.
            } catch (Exception failure) {
                reply.accept("Configuration reload failed while reading " + stage
                        + "; active types, placement limits, plot definitions and last-valid cache were preserved.");
                return false;
            }
        }
        reply.accept("Reload complete: rent types, placement limits and plot definitions updated. Occupied plots retain their saved terms.");
        return true;
    }
    public static void reload(MinecraftServer server, Consumer<String> reply) {
        if (busy) { reply.accept("A plot reload is already running."); return; }
        boolean remote = CPlotsConfig.COMMON.plotSheetEnabled.get();
        var c = CPlotsConfig.COMMON;
        var settings = remote ? new PlotSheetClient.Settings(c.plotSheetId.get(), c.plotSheetTab.get(), c.plotSheetCsvUrl.get(), c.plotSheetApi.get(), c.plotSheetCredentialsFile.get()) : EMPTY;
        Set<String> types = Set.copyOf(RentAcceptorTypesFile.list.keySet());
        long generation = session;
        var target = store;
        busy = true;
        reply.accept("Plot definition reload started.");
        executor.execute(() -> {
            Map<String, PlotEntry> entries = null;
            try {
                var rows = remote ? PlotSheetClient.download(settings) : PlotDocument.local(PlotDefinitionStore.read(LOCAL));
                synchronized (lifecycle) {
                    if (Thread.currentThread().isInterrupted() || generation != session) return;
                    entries = target.prepare(rows, types);
                }
            } catch (Exception failure) {
                // Never log exceptions or remote content: they may contain secrets.
            }
            Map<String, PlotEntry> result = entries;
            server.execute(() -> {
                if (generation != session) return;
                busy = false;
                if (result == null) { reply.accept("Plot reload failed (download, authentication, validation or cache write); active definitions and last-valid cache preserved."); return; }
                publish(result);
                reply.accept("Reloaded " + result.size() + " plot definitions. Occupied plots retain their saved settings until vacant and reset.");
            });
        });
    }
    public static final class PlotEntry {
        private final String rentType;
        private final float rentTimeHours;
        private final long rentCost;
        private final boolean autoReset;
        private final long resetTimeSeconds;
        public PlotEntry(String type, float hours, long cost, boolean reset, long seconds) {
            rentType = type; rentTimeHours = hours; rentCost = cost; autoReset = reset; resetTimeSeconds = seconds;
        }
        public String getRentType() { return rentType; }
        public float getRentTimeHours() { return rentTimeHours; }
        public long getRentCost() { return rentCost; }
        public boolean isAutoReset() { return autoReset; }
        public long getResetTimeSeconds() { return resetTimeSeconds; }
    }
}



