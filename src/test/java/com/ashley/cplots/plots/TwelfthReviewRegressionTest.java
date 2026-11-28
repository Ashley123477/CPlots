package com.ashley.cplots.plots;

import com.ashley.cplots.api.util.helper.RentBankBalance;
import com.ashley.cplots.api.util.helper.RentType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class TwelfthReviewRegressionTest {
    @TempDir Path directory;
    @Test void conflictingCaseVariantsRejectBeforeReplacingDefinitionCache() throws Exception {
        var store = new PlotDefinitionStore(directory.resolve("cache.json"));
        var rows = PlotDocument.csv("plotName,rentType,rentTimeHours,rentCost,autoReset,resetTimeSeconds\nroom,Residential,1,100,false,60\n");
        store.prepare(rows, Set.of("Residential"));
        byte[] original = Files.readAllBytes(directory.resolve("cache.json"));
        assertThrows(IllegalArgumentException.class, () -> store.prepare(rows, Set.of("Residential", "residential")));
        assertThrows(IllegalArgumentException.class, () -> store.recover(Set.of("Residential", "RESIDENTIAL")));
        assertArrayEquals(original, Files.readAllBytes(directory.resolve("cache.json")));
        assertDoesNotThrow(() -> RentType.requireUnique(Set.of("Residential", "Commercial")));
        // Same folding behavior as equalsIgnoreCase, including Unicode case variants.
        assertThrows(IllegalArgumentException.class, () -> RentType.requireUnique(List.of("I", "\u0131")));
    }
    @Test void bankLookupRunsAtMostOncePerSecondAndRefreshesAfterWalletRemoval() {
        var cache = new RentBankBalance(); var calls = new AtomicInteger();
        for (int tick = 0; tick < 20; tick++) {
            cache.refresh(tick, false, () -> calls.incrementAndGet() * 100L);
            for (int frame = 0; frame < 100; frame++) assertEquals(100, cache.balance());
        }
        assertEquals(1, calls.get());
        cache.refresh(20, false, () -> calls.incrementAndGet() * 100L);
        assertEquals(200, cache.balance()); assertEquals(2, calls.get());
        cache.refresh(21, true, () -> { fail("Wallet triggered network traversal"); return 0; });
        assertEquals(-1, cache.balance());
        cache.refresh(22, false, () -> calls.incrementAndGet() * 100L);
        assertEquals(300, cache.balance());
        cache.refresh(0, false, () -> -1); // New world/clock rollback, disconnected bank.
        assertEquals(-1, cache.balance());
        cache.refresh(1, false, () -> { fail("Missing bank was scanned every tick"); return 0; });
        cache.refresh(20, false, () -> 700);
        assertEquals(700, cache.balance());
    }
}
