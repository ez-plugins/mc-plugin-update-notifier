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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MavenMetadataUpdateChecker implements UpdateSource {
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(8);
    private static final String DEFAULT_USER_AGENT = "ez-plugins/maven-metadata-checker/1.0";
    private static final Pattern LATEST_PATTERN = Pattern.compile("<latest>([^<]+)</latest>");
    private static final Pattern RELEASE_PATTERN = Pattern.compile("<release>([^<]+)</release>");
    private static final Pattern VERSION_PATTERN = Pattern.compile("<version>([^<]+)</version>");

    private final String metadataUrl;
    private final String currentVersion;
    private final String userAgent;
    private final Duration timeout;
    private final HttpClient httpClient;

    private MavenMetadataUpdateChecker(Builder builder) {
        this.metadataUrl = builder.metadataUrl;
        this.currentVersion = builder.currentVersion;
        this.userAgent = builder.userAgent;
        this.timeout = builder.timeout;
        this.httpClient = builder.httpClient;
    }

    public static Builder builder(String metadataUrl, String currentVersion) {
        return new Builder(metadataUrl, currentVersion);
    }

    public UpdateResult checkNow() {
        try {
            String latest = fetchLatestVersion();
            boolean hasUpdate = VersionComparator.isNewer(
                    VersionComparator.normalize(currentVersion),
                    VersionComparator.normalize(latest)
            );
            return UpdateResult.success(hasUpdate, currentVersion, latest, latest, metadataUrl, Instant.now());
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
                return UpdateResult.success(hasUpdate, currentVersion, latest, latest, metadataUrl, Instant.now());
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
                    "Unexpected async Maven metadata check failure.",
                    cause
            ));
        });
    }

    @Override
    public String getSourceName() {
        return "maven-metadata";
    }

    private String fetchLatestVersion() throws UpdateCheckException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(metadataUrl))
                .GET()
                .header("User-Agent", userAgent)
                .timeout(timeout)
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.net.http.HttpTimeoutException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.TIMEOUT, "Maven metadata request timed out.", e);
        } catch (IOException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Maven metadata request failed.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Maven metadata request interrupted.", e);
        }
        if (response.statusCode() == 404) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NOT_FOUND, "maven-metadata.xml not found.");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.UNKNOWN_HTTP_ERROR,
                    "Unexpected Maven metadata HTTP status: " + response.statusCode());
        }

        String body = response.body() == null ? "" : response.body();
        String latest = findFirst(body, LATEST_PATTERN);
        if (latest == null) {
            latest = findFirst(body, RELEASE_PATTERN);
        }
        if (latest == null) {
            latest = findLast(body, VERSION_PATTERN);
        }
        if (latest == null || latest.isBlank()) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.INVALID_RESPONSE,
                    "No version found in maven-metadata.xml");
        }
        return VersionComparator.normalize(latest);
    }

    private static String findFirst(String body, Pattern pattern) {
        Matcher matcher = pattern.matcher(body);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return null;
    }

    private static String findLast(String body, Pattern pattern) {
        Matcher matcher = pattern.matcher(body);
        String value = null;
        while (matcher.find()) {
            value = matcher.group(1).trim();
        }
        return value;
    }

    public static final class Builder {
        private final String metadataUrl;
        private final String currentVersion;
        private String userAgent = DEFAULT_USER_AGENT;
        private Duration timeout = DEFAULT_TIMEOUT;
        private HttpClient httpClient = HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build();

        private Builder(String metadataUrl, String currentVersion) {
            this.metadataUrl = requireText(metadataUrl, "metadataUrl");
            this.currentVersion = requireText(currentVersion, "currentVersion");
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

        public MavenMetadataUpdateChecker build() {
            return new MavenMetadataUpdateChecker(this);
        }

        private static String requireText(String value, String field) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(field + " must not be blank.");
            }
            return value;
        }
    }
}
