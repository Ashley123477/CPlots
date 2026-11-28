package com.ashley.cplots.plots;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.Flow;

public final class PlotSheetClient {
    public record Settings(String spreadsheetId, String tab, String publishedCsvUrl, boolean api, String credentialsFile) {
        public Settings(String spreadsheetId, String tab, String publishedCsvUrl, boolean api) {
            this(spreadsheetId, tab, publishedCsvUrl, api, "");
        }
    }
    private PlotSheetClient() {}
    private static PlotSheetAuthentication authentication = new PlotSheetAuthentication();
    public static void clearAuthentication() { authentication = new PlotSheetAuthentication(); }

    public static List<PlotRow> download(Settings settings) throws IOException, InterruptedException {
        return download(settings, authentication);
    }

    static List<PlotRow> download(Settings settings, PlotSheetAuthentication authentication) throws IOException, InterruptedException {
        return download(settings, authentication, (request, api) -> {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(api ? HttpClient.Redirect.NEVER : HttpClient.Redirect.NORMAL).build();
            HttpResponse<byte[]> response = client.send(request, ignored -> new BoundedBody());
            return new DownloadResponse(response.statusCode(), response.body());
        });
    }

    record DownloadResponse(int statusCode, byte[] body) {}
    @FunctionalInterface interface Transport {
        DownloadResponse send(HttpRequest request, boolean api) throws IOException, InterruptedException;
    }
    static List<PlotRow> download(Settings settings, PlotSheetAuthentication authentication, Transport transport) throws IOException, InterruptedException {
        boolean googleSource = settings.api() || settings.publishedCsvUrl().isBlank();
        if (googleSource && !settings.spreadsheetId().matches("[A-Za-z0-9_-]+"))
            throw new IOException("Configure plotSheetId before enabling Google Sheets loading");
        if (googleSource && settings.tab().isBlank()) throw new IOException("Configure plotSheetTab before enabling Google Sheets loading");
        String encodedTab = URLEncoder.encode(settings.tab(), StandardCharsets.UTF_8);
        String url;
        HttpRequest.Builder request;
        if (settings.api()) {
            String range = "'" + settings.tab().replace("'", "''") + "'!A:F";
            url = "https://sheets.googleapis.com/v4/spreadsheets/" + settings.spreadsheetId() +
                    "/values/" + URLEncoder.encode(range, StandardCharsets.UTF_8).replace("+", "%20") +
                    "?valueRenderOption=UNFORMATTED_VALUE&majorDimension=ROWS";
            request = HttpRequest.newBuilder(URI.create(url));
            String token = authentication.token(settings.credentialsFile());
            try {
                request.header("Authorization", "Bearer " + token);
            } catch (IllegalArgumentException invalidToken) {
                // HttpRequest's exception message can echo an invalid header value.
                throw new IOException("Google Sheets access token is not a valid HTTP authorization value");
            }
        } else {
            url = settings.publishedCsvUrl().isBlank() ?
                    "https://docs.google.com/spreadsheets/d/" + settings.spreadsheetId() +
                            "/gviz/tq?tqx=out:csv&sheet=" + encodedTab : settings.publishedCsvUrl();
            URI uri = URI.create(url);
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null)
                throw new IOException("CSV URL must be an HTTPS URL without embedded credentials");
            request = HttpRequest.newBuilder(uri);
        }
        request.timeout(Duration.ofSeconds(30)).header("Accept", settings.api() ? "application/json" : "text/csv").GET();
        DownloadResponse response = transport.send(request.build(), settings.api());
        {
            if (response.statusCode() != 200)
                throw new IOException("Google plot download returned HTTP " + response.statusCode() +
                        "; check publishing/sharing or API authorization");
            byte[] bytes = response.body();
            if (bytes.length > 8388608) throw new IOException("Plot document exceeds 8 MiB");
            String data;
            try {
                data = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes)).toString();
            } catch (CharacterCodingException e) { throw new IOException("Google plot download is not valid UTF-8"); }
            return settings.api() ? PlotDocument.sheetJson(data) : PlotDocument.csv(data);
        }
    }

    // Waiting for the entire bounded body keeps HttpRequest.timeout effective for slow/truncated responses.
    private static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> body = new CompletableFuture<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private Flow.Subscription subscription;
        public CompletionStage<byte[]> getBody() { return body; }
        public void onSubscribe(Flow.Subscription subscription) { this.subscription = subscription; subscription.request(1); }
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer buffer : buffers) {
                if ((long) bytes.size() + buffer.remaining() > 8388608) {
                    subscription.cancel(); body.completeExceptionally(new IOException("Google plot download exceeds 8 MiB")); return;
                }
                byte[] chunk = new byte[buffer.remaining()]; buffer.get(chunk); bytes.writeBytes(chunk);
            }
            subscription.request(1);
        }
        public void onError(Throwable error) { body.completeExceptionally(error); }
        public void onComplete() { body.complete(bytes.toByteArray()); }
    }
}


