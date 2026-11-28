package com.ashley.cplots.plots;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;
import com.ashley.cplots.file.PlotsFile.PlotEntry;

/** Immutable snapshots; cache commit must succeed before active publication. */
public final class PlotDefinitionStore {
    private final Path cache;
    @FunctionalInterface interface AtomicCommit { void move(Path source, Path target) throws IOException; }
    private final AtomicCommit commit;
    private volatile Map<String, PlotEntry> active = Map.of();
    public PlotDefinitionStore(Path cache) {
        this(cache, (source, target) -> Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING));
    }
    PlotDefinitionStore(Path cache, AtomicCommit commit) { this.cache = cache; this.commit = commit; }
    public Map<String, PlotEntry> active() { return active; }
    public static Map<String, PlotEntry> candidate(List<PlotRow> rows, Set<String> types) {
        PlotRow.validateTypes(rows, types);
        Map<String, PlotEntry> entries = new LinkedHashMap<>();
        for (PlotRow row : rows) {
            String type = types.stream().filter(t -> t.equalsIgnoreCase(row.rentType())).sorted().findFirst().orElseThrow();
            var entry = new PlotEntry(type, row.rentTimeHours(), row.rentCost(), row.autoReset(), row.resetTimeSeconds());
            if (entries.putIfAbsent(row.plotName(), entry) != null) throw new IllegalArgumentException("Duplicate plot key");
        }
        return Collections.unmodifiableMap(entries);
    }
    public Map<String, PlotEntry> prepare(List<PlotRow> rows, Set<String> types) throws IOException {
        Map<String, PlotEntry> entries = candidate(rows, types);
        Files.createDirectories(cache.toAbsolutePath().getParent());
        Path temp = Files.createTempFile(cache.toAbsolutePath().getParent(), "plots-cache-", ".tmp");
        try {
            Files.writeString(temp, PlotDocument.normalized(rows), StandardCharsets.UTF_8);
            // Deliberately no non-atomic fallback: failure must preserve the previous cache.
            commit.move(temp, cache);
        } finally {
            // Cleanup cannot turn an already committed valid snapshot into a reported failure.
            try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
        }
        return entries;
    }
    public void publish(Map<String, PlotEntry> entries) { active = entries; }
    public Map<String, PlotEntry> recover(Set<String> types) throws IOException {
        return candidate(PlotDocument.local(read(cache)), types);
    }
    public static String read(Path path) throws IOException {
        if (Files.size(path) > 8388608) throw new IOException("Plot document too large");
        return Files.readString(path, StandardCharsets.UTF_8);
    }
}
