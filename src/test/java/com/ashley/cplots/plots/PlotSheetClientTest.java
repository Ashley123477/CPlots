package com.ashley.cplots.plots;

import com.ashley.cplots.internal.com.google.auth.oauth2.*;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PlotSheetClientTest {
    private static final String CSV = "plotName,rentType,rentTimeHours,rentCost,autoReset,resetTimeSeconds\nroom,Residential,0.25,100,true,10\n";
    @Test void publicCsvDownloadDoesNotAuthenticate() throws Exception {
        var settings = new PlotSheetClient.Settings("", "", "https://example.invalid/plots.csv", false, "unused.json");
        var auth = new PlotSheetAuthentication(path -> { throw new AssertionError("Public mode authenticated"); }, () -> { throw new AssertionError(); });
        var rows = PlotSheetClient.download(settings, auth, (request, api) -> {
            assertFalse(api); assertEquals("https://example.invalid/plots.csv", request.uri().toString());
            assertTrue(request.headers().firstValue("Authorization").isEmpty());
            assertEquals(java.time.Duration.ofSeconds(30), request.timeout().orElseThrow());
            return new PlotSheetClient.DownloadResponse(200, CSV.getBytes(StandardCharsets.UTF_8));
        });
        assertEquals("room", rows.getFirst().plotName()); assertEquals(.25f, rows.getFirst().rentTimeHours());
    }
    @Test void apiDownloadUsesReadonlyCredentialsAndEscapedTabAndFractionalValues() throws Exception {
        var auth = new PlotSheetAuthentication(path -> GoogleCredentials.create(new AccessToken("test-token", new Date(System.currentTimeMillis() + 3600000))), () -> null);
        var rows = PlotSheetClient.download(new PlotSheetClient.Settings("test-sheet", "Owner's plots", "", true, "account.json"), auth, (request, api) -> {
            assertTrue(api); assertEquals("Bearer test-token", request.headers().firstValue("Authorization").orElseThrow());
            assertEquals("sheets.googleapis.com", request.uri().getHost());
            assertTrue(request.uri().getPath().endsWith("/'Owner''s plots'!A:F"));
            assertTrue(request.uri().getQuery().contains("valueRenderOption=UNFORMATTED_VALUE"));
            return new PlotSheetClient.DownloadResponse(200, "{\"values\":[[\"plotName\",\"rentType\",\"rentTimeHours\",\"rentCost\",\"autoReset\",\"resetTimeSeconds\"],[\"room\",\"Residential\",0.25,100,true,10]]}".getBytes(StandardCharsets.UTF_8));
        });
        assertEquals(PlotDocument.csv(CSV), rows);
    }
    @Test void failedHttpInvalidUtf8AndOversizedDownloadsAreRejected() {
        var settings = new PlotSheetClient.Settings("", "", "https://example.invalid/plots.csv", false, "");
        for (var response : List.of(new PlotSheetClient.DownloadResponse(403, "secret endpoint detail".getBytes(StandardCharsets.UTF_8)),
                new PlotSheetClient.DownloadResponse(200, new byte[]{(byte) 0xC3, 0x28}),
                new PlotSheetClient.DownloadResponse(200, new byte[8388609]))) {
            IOException failure = assertThrows(IOException.class, () -> PlotSheetClient.download(settings, new PlotSheetAuthentication(), (r, a) -> response));
            assertFalse(failure.getMessage().contains("secret endpoint detail"));
        }
    }
    @Test void unsafeSourceConfigurationFailsBeforeDownload() {
        for (String url : List.of("http://example.invalid/plots.csv", "https://user:password@example.invalid/plots.csv")) {
            assertThrows(IOException.class, () -> PlotSheetClient.download(new PlotSheetClient.Settings("", "", url, false, ""), new PlotSheetAuthentication(), (r, a) -> { throw new AssertionError(); }));
        }
    }
}
