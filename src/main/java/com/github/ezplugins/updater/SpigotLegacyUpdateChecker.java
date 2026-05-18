package com.github.ezplugins.updater;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class SpigotLegacyUpdateChecker implements UpdateSource {
    private static final String DEFAULT_BASE_URL = "https://api.spigotmc.org/legacy/update.php";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(8);
    private static final String DEFAULT_USER_AGENT = "ez-plugins/spigot-update-checker/1.0";

    private final int resourceId;
    private final String currentVersion;
    private final String baseUrl;
    private final String userAgent;
    private final Duration timeout;
    private final HttpClient httpClient;

    private SpigotLegacyUpdateChecker(Builder builder) {
        this.resourceId = builder.resourceId;
        this.currentVersion = builder.currentVersion;
        this.baseUrl = builder.baseUrl;
        this.userAgent = builder.userAgent;
        this.timeout = builder.timeout;
        this.httpClient = builder.httpClient;
    }

    public static Builder builder(int resourceId, String currentVersion) {
        return new Builder(resourceId, currentVersion);
    }

    public UpdateResult checkNow() {
        try {
            String latest = fetchLatestVersion();
            boolean hasUpdate = VersionComparator.isNewer(
                    VersionComparator.normalize(currentVersion),
                    VersionComparator.normalize(latest)
            );
            return UpdateResult.success(hasUpdate, currentVersion, latest, latest, null, Instant.now());
        } catch (UpdateCheckException e) {
            return UpdateResult.failure(currentVersion, e);
        }
    }

    public CompletableFuture<UpdateResult> checkNowAsync() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String latest = fetchLatestVersion();
                boolean hasUpdate = VersionComparator.isNewer(
                        VersionComparator.normalize(currentVersion),
                        VersionComparator.normalize(latest)
                );
                return UpdateResult.success(hasUpdate, currentVersion, latest, latest, null, Instant.now());
            } catch (UpdateCheckException e) {
                throw new CompletionException(e);
            }
        }).exceptionally(ex -> {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            if (cause instanceof UpdateCheckException) {
                return UpdateResult.failure(currentVersion, (UpdateCheckException) cause);
            }
            return UpdateResult.failure(currentVersion, new UpdateCheckException(
                    UpdateCheckException.ErrorType.NETWORK_ERROR,
                    "Unexpected async Spigot check failure.",
                    cause
            ));
        });
    }

    @Override
    public String getSourceName() {
        return "spigot-legacy";
    }

    private String fetchLatestVersion() throws UpdateCheckException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "?resource=" + resourceId))
                .GET()
                .header("User-Agent", userAgent)
                .timeout(timeout)
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.net.http.HttpTimeoutException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.TIMEOUT, "Spigot request timed out.", e);
        } catch (IOException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Spigot request failed.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Spigot request interrupted.", e);
        }

        if (response.statusCode() == 404) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NOT_FOUND, "Spigot resource not found.");
        }
        if (response.statusCode() == 429) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.RATE_LIMITED, "Spigot rate limit exceeded.");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.UNKNOWN_HTTP_ERROR,
                    "Unexpected Spigot HTTP status: " + response.statusCode());
        }

        String body = response.body() == null ? "" : response.body().trim();
        if (body.isEmpty()) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.INVALID_RESPONSE, "Spigot returned empty version.");
        }
        return VersionComparator.normalize(body);
    }

    public static final class Builder {
        private final int resourceId;
        private final String currentVersion;
        private String baseUrl = DEFAULT_BASE_URL;
        private String userAgent = DEFAULT_USER_AGENT;
        private Duration timeout = DEFAULT_TIMEOUT;
        private HttpClient httpClient = HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build();

        private Builder(int resourceId, String currentVersion) {
            if (resourceId <= 0) {
                throw new IllegalArgumentException("resourceId must be > 0");
            }
            this.resourceId = resourceId;
            this.currentVersion = requireText(currentVersion, "currentVersion");
        }

        public Builder baseUrl(String baseUrl) {
            this.baseUrl = requireText(baseUrl, "baseUrl");
            return this;
        }

        public Builder userAgent(String userAgent) {
            this.userAgent = requireText(userAgent, "userAgent");
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        Builder httpClient(HttpClient httpClient) {
            this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
            return this;
        }

        public SpigotLegacyUpdateChecker build() {
            return new SpigotLegacyUpdateChecker(this);
        }

        private static String requireText(String value, String field) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(field + " must not be blank.");
            }
            return value;
        }
    }
}
