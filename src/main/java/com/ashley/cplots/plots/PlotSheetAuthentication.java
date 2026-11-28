package com.ashley.cplots.plots;

import com.ashley.cplots.internal.com.google.auth.oauth2.GoogleCredentials;
import com.ashley.cplots.internal.com.google.auth.oauth2.ServiceAccountCredentials;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

/** Server-owned credentials and token cache; called only on the trade I/O executor. */
final class PlotSheetAuthentication {
    static final String READONLY_SCOPE = "https://www.googleapis.com/auth/spreadsheets.readonly";
    @FunctionalInterface interface CredentialLoader { GoogleCredentials load(Path path) throws IOException; }
    private final CredentialLoader loader;
    private final Supplier<String> externalToken;
    private Path loadedPath;
    private GoogleCredentials credentials;

    PlotSheetAuthentication() {
        this(PlotSheetAuthentication::loadServiceAccount, () -> System.getenv("CPLOTS_GOOGLE_ACCESS_TOKEN"));
    }

    PlotSheetAuthentication(CredentialLoader loader, Supplier<String> externalToken) {
        this.loader = loader;
        this.externalToken = externalToken;
    }

    static GoogleCredentials loadServiceAccount(Path path) throws IOException {
        // Type-specific loading rejects unrelated credential types and uses no ambient credentials.
        try (var input = Files.newInputStream(path)) {
            return ServiceAccountCredentials.fromStream(input).createScoped(List.of(READONLY_SCOPE));
        }
    }

    synchronized String token(String file) throws IOException {
        if (file.isBlank()) {
            credentials = null;
            loadedPath = null;
            String token = externalToken.get();
            if (token == null || token.isBlank())
                throw new IOException("API mode requires plotSheetCredentialsFile or CPLOTS_GOOGLE_ACCESS_TOKEN");
            return token;
        }
        try {
            Path path = Path.of(file).toAbsolutePath().normalize();
            if (!path.equals(loadedPath)) {
                credentials = null;
                loadedPath = null;
                credentials = loader.load(path);
                loadedPath = path;
            }
            credentials.refreshIfExpired();
            var token = credentials.getAccessToken();
            if (token == null || token.getTokenValue() == null || token.getTokenValue().isBlank())
                throw new IOException();
            return token.getTokenValue();
        } catch (IOException | RuntimeException failure) {
            // Library exceptions can contain token endpoint bodies, JSON or key data.
            // Do not retain the cause: callers surface errors in logs and operator chat.
            throw new IOException("Google Sheets service-account authentication failed; check the credentials file, account/key status and network access");
        }
    }
}

