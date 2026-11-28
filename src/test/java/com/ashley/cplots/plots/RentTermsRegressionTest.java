package com.ashley.cplots.plots;

import com.ashley.cplots.api.util.helper.RentDuration;
import com.ashley.cplots.file.RentAcceptorTypesFile;
import com.ashley.cplots.persistence.PlotLedger;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RentTermsRegressionTest {
    @TempDir Path directory;
    private static final String HEADER = "plotName,rentType,rentTimeHours,rentCost,autoReset,resetTimeSeconds\n";
    @Test void longTermsRecoverFromDefinitionCacheAndLedgerWithoutReducingPaidTime() throws Exception {
        var store = new PlotDefinitionStore(directory.resolve("cache.json"));
        store.prepare(PlotDocument.csv(HEADER + "room,Residential,9000,100,true,60\n"), Set.of("Residential"));
        var entry = new PlotDefinitionStore(directory.resolve("cache.json")).recover(Set.of("Residential")).get("room");
        assertTrue(RentDuration.validHours(entry.getRentTimeHours()));
        assertEquals(32_400_000, RentDuration.seconds(entry.getRentTimeHours()));
        var ledger = new PlotLedger(); var lease = new PlotLedger.Lease();
        lease.dimension = "minecraft:the_nether"; lease.hours = entry.getRentTimeHours();
        lease.tenant = UUID.randomUUID(); lease.beginTenancy(); lease.expires = 1_000L + 32_400_000 + 7200;
        ledger.leases.put(lease.key(), lease);
        var loaded = new Gson().fromJson(new Gson().toJson(ledger), PlotLedger.class).leases.get(lease.key());
        assertTrue(RentDuration.validHours(loaded.hours));
        assertEquals(lease.expires, loaded.expires);
        assertEquals(lease.tenant, loaded.tenant); assertEquals(lease.tenancyId, loaded.tenancyId);
    }
    @Test void durationBoundariesAndFractionalSecondsUseOneContract() {
        float maximum = Math.nextDown((float)(Integer.MAX_VALUE / 3600d));
        assertTrue(RentDuration.validHours(maximum));
        assertEquals((long)Math.ceil(maximum * 3600d), RentDuration.seconds(maximum));
        assertEquals(1, RentDuration.seconds(0.00001f));
        for (float invalid : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY, 1_000_000}) {
            assertFalse(RentDuration.validHours(invalid));
            assertThrows(IllegalArgumentException.class, () -> RentDuration.seconds(invalid));
            assertThrows(IllegalArgumentException.class, () -> PlotDocument.csv(HEADER + "room,Residential," + invalid + ",100,true,60\n"));
        }
    }
    @Test void caseVariantsUseCanonicalLimitAndCountLegacyRecordsAcrossDimensions() throws Exception {
        var old = RentAcceptorTypesFile.list;
        try {
            RentAcceptorTypesFile.list = Map.of("Residential", 3, "Commercial", 2);
            var store = new PlotDefinitionStore(directory.resolve("cache.json"));
            var entries = store.prepare(PlotDocument.csv(HEADER + "room,rEsIdEnTiAl,1,100,false,60\n"), RentAcceptorTypesFile.list.keySet());
            assertEquals("Residential", entries.get("room").getRentType());
            assertEquals("Residential", store.recover(RentAcceptorTypesFile.list.keySet()).get("room").getRentType());
            for (String type : List.of("Residential", "residential", "RESIDENTIAL", "rEsIdEnTiAl")) assertEquals(3, RentAcceptorTypesFile.getLimit(type));
            UUID team = UUID.randomUUID(); var ledger = new PlotLedger();
            for (String dimension : List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end")) {
                var lease = new PlotLedger.Lease(); lease.dimension = dimension; lease.type = dimension.endsWith("overworld") ? "Residential" : "residential";
                lease.tenant = team; ledger.leases.put(lease.key(), lease);
            }
            var loaded = new Gson().fromJson(new Gson().toJson(ledger), PlotLedger.class);
            assertEquals(3, loaded.count(team, "RESIDENTIAL"));
            assertTrue(loaded.count(team, "residential") >= RentAcceptorTypesFile.getLimit("residential"));
        } finally { RentAcceptorTypesFile.list = old; }
    }
}
