package com.ashley.cplots.plots;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PlotLoadingTest {
    @TempDir Path directory;
    private static final Set<String> TYPES = Set.of("Residential", "Commercial");
    private static final String HEADER = "plotName,rentType,rentTimeHours,rentCost,autoReset,resetTimeSeconds\n";
    private static final String GOOD = HEADER + "room,Residential,0.25,100,true,10\n";
    @Test void csvAndApiAndLocalPreserveFractionalHoursAndKeys() {
        var rows = PlotDocument.csv(GOOD);
        var api = PlotDocument.sheetJson("{\"values\":[[\"plotName\",\"rentType\",\"rentTimeHours\",\"rentCost\",\"autoReset\",\"resetTimeSeconds\"],[\"room\",\"Residential\",0.25,100,true,10]]}");
        assertEquals(rows, api);
        assertEquals(rows, PlotDocument.local(PlotDocument.normalized(rows)));
        assertEquals(.25f, rows.getFirst().entry().getRentTimeHours());
    }
    @Test void successfulCommitAndOfflineRestartRecovery() throws Exception {
        Path cache = directory.resolve("cache.json");
        var store = new PlotDefinitionStore(cache);
        var candidate = store.prepare(PlotDocument.csv(GOOD), TYPES);
        assertTrue(store.active().isEmpty());
        store.publish(candidate);
        var restart = new PlotDefinitionStore(cache);
        restart.publish(restart.recover(TYPES));
        assertEquals(.25f, restart.active().get("room").getRentTimeHours());
        assertThrows(UnsupportedOperationException.class, () -> restart.active().clear());
    }
    @Test void invalidCandidatesPreserveBothSnapshots() throws Exception {
        var cache = directory.resolve("cache.json");
        var store = new PlotDefinitionStore(cache);
        store.publish(store.prepare(PlotDocument.csv(GOOD), TYPES));
        var before = store.active(); String saved = Files.readString(cache);
        for (String csv : List.of(GOOD + "room,Residential,1,2,false,0\n", GOOD.replace("Residential", "Unknown"),
                GOOD.replace("0.25", "NaN"), GOOD.replace("0.25", "Infinity"), GOOD.replace("0.25", "0"),
                GOOD.replace("0.25", "-1"), GOOD.replace("0.25", "1000000"), GOOD.replace(",100,", ",1.5,"),
                GOOD.replace(",100,", ",-1,"), GOOD.replace(",10\n", ",9223372036854775808\n"),
                GOOD.replace("true", "maybe"), HEADER + "partial,Residential\n", "<html>login</html>", GOOD + "\"unterminated")) {
            assertThrows(RuntimeException.class, () -> store.prepare(PlotDocument.csv(csv), TYPES));
            assertSame(before, store.active()); assertEquals(saved, Files.readString(cache));
        }
        assertThrows(RuntimeException.class, () -> PlotDocument.local("{\"room\":{},\"room\":{}}"));
        assertThrows(RuntimeException.class, () -> PlotDocument.local("{} garbage"));
    }
    @Test void cacheWriteFailurePreservesActiveAndPreviousCache() throws Exception {
        Path cache = directory.resolve("cache.json");
        var initial = new PlotDefinitionStore(cache);
        var previous = initial.prepare(PlotDocument.csv(GOOD), TYPES);
        String saved = Files.readString(cache);
        var store = new PlotDefinitionStore(cache, (source, target) -> {
            throw new java.nio.file.AtomicMoveNotSupportedException(source.toString(), target.toString(), "test failure");
        });
        store.publish(previous);
        var before = store.active();
        assertThrows(java.io.IOException.class, () -> store.prepare(PlotDocument.csv(GOOD.replace("0.25", "0.5")), TYPES));
        assertSame(before, store.active()); assertEquals(saved, Files.readString(cache));
        try (var files = Files.list(directory)) { assertEquals(1, files.count()); }
    }
    @Test void authenticationFailureCannotReachCacheCommit() throws Exception {
        Path cache = directory.resolve("cache.json"); var store = new PlotDefinitionStore(cache);
        store.publish(store.prepare(PlotDocument.csv(GOOD), TYPES));
        var before = store.active(); String saved = Files.readString(cache);
        var settings = new PlotSheetClient.Settings("test-sheet", "Plots", "", true, directory.resolve("missing.json").toString());
        assertThrows(java.io.IOException.class, () -> store.prepare(PlotSheetClient.download(settings), TYPES));
        assertSame(before, store.active()); assertEquals(saved, Files.readString(cache));
    }
    @Test void corruptCacheIsRejectedAndEmptySheetIntentionallyDeletesDefinitions() throws Exception {
        Path cache = directory.resolve("cache.json"); Files.writeString(cache, "broken");
        assertThrows(RuntimeException.class, () -> new PlotDefinitionStore(cache).recover(TYPES));
        assertTrue(PlotDefinitionStore.candidate(PlotDocument.csv(HEADER), TYPES).isEmpty());
    }
}
