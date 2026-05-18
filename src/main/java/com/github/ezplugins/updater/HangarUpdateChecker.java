package com.github.ezplugins.updater;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HangarUpdateChecker implements UpdateSource {
    private static final String DEFAULT_API_BASE_URL = "https://hangar.papermc.io/api/v1";
    private static final String DEFAULT_USER_AGENT = "ez-plugins/hangar-update-checker/1.0";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(8);
    private static final Pattern NAME_PATTERN = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern CREATED_AT_PATTERN = Pattern.compile("\"createdAt\"\\s*:\\s*\"([^\"]+)\"");

    private final String author;
    private final String project;
    private final String currentVersion;
    private final String platform;
    private final String apiBaseUrl;
    private final String userAgent;
    private final Duration timeout;
    private final HttpClient httpClient;

    private HangarUpdateChecker(Builder builder) {
        this.author = builder.author;
        this.project = builder.project;
        this.currentVersion = builder.currentVersion;
        this.platform = builder.platform;
        this.apiBaseUrl = builder.apiBaseUrl;
        this.userAgent = builder.userAgent;
        this.timeout = builder.timeout;
        this.httpClient = builder.httpClient;
    }

    public static Builder builder(String author, String project, String currentVersion) {
        return new Builder(author, project, currentVersion);
    }

    public UpdateResult checkNow() {
        try {
            HangarVersion latest = fetchLatestVersion();
            boolean hasUpdate = VersionComparator.isNewer(
                    VersionComparator.normalize(currentVersion),
                    VersionComparator.normalize(latest.name)
            );
            return UpdateResult.success(hasUpdate, currentVersion, latest.name, latest.name, latest.releaseUrl, latest.publishedAt);
        } catch (UpdateCheckException e) {
            return UpdateResult.failure(currentVersion, e);
        }
    }

    public CompletableFuture<UpdateResult> checkNowAsync() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                HangarVersion latest = fetchLatestVersion();
                boolean hasUpdate = VersionComparator.isNewer(
                        VersionComparator.normalize(currentVersion),
                        VersionComparator.normalize(latest.name)
                );
                return UpdateResult.success(hasUpdate, currentVersion, latest.name, latest.name, latest.releaseUrl, latest.publishedAt);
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
                    "Unexpected async Hangar check failure.",
                    cause
            ));
        });
    }

    @Override
    public String getSourceName() {
        return "hangar";
    }

    private HangarVersion fetchLatestVersion() throws UpdateCheckException {
        String url = String.format(
                "%s/projects/%s/%s/versions?limit=1&offset=0&platform=%s",
                apiBaseUrl,
                urlEncode(author),
                urlEncode(project),
                urlEncode(platform)
        );
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .timeout(timeout)
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.net.http.HttpTimeoutException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.TIMEOUT, "Hangar request timed out.", e);
        } catch (IOException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Hangar request failed.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Hangar request interrupted.", e);
        }
        if (response.statusCode() == 404) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NOT_FOUND, "Hangar project not found.");
        }
        if (response.statusCode() == 429) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.RATE_LIMITED, "Hangar rate limit exceeded.");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.UNKNOWN_HTTP_ERROR,
                    "Unexpected Hangar HTTP status: " + response.statusCode());
        }

        String body = response.body() == null ? "" : response.body();
        Matcher nameMatcher = NAME_PATTERN.matcher(body);
        if (!nameMatcher.find()) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.INVALID_RESPONSE,
                    "No Hangar version in response.");
        }
        String name = nameMatcher.group(1);
        Matcher createdAtMatcher = CREATED_AT_PATTERN.matcher(body);
        Instant publishedAt = Instant.now();
        if (createdAtMatcher.find()) {
            try {
                publishedAt = Instant.parse(createdAtMatcher.group(1));
            } catch (Exception ignored) {
                publishedAt = Instant.now();
            }
        }
        String releaseUrl = "https://hangar.papermc.io/" + author + "/" + project + "/versions/" + name;
        return new HangarVersion(name, releaseUrl, publishedAt);
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static final class HangarVersion {
        private final String name;
        private final String releaseUrl;
        private final Instant publishedAt;

        private HangarVersion(String name, String releaseUrl, Instant publishedAt) {
            this.name = name;
            this.releaseUrl = releaseUrl;
            this.publishedAt = publishedAt;
        }
    }

    public static final class Builder {
        private final String author;
        private final String project;
        private final String currentVersion;
        private String platform = "PAPER";
        private String apiBaseUrl = DEFAULT_API_BASE_URL;
        private String userAgent = DEFAULT_USER_AGENT;
        private Duration timeout = DEFAULT_TIMEOUT;
        private HttpClient httpClient = HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build();

        private Builder(String author, String project, String currentVersion) {
            this.author = requireText(author, "author");
            this.project = requireText(project, "project");
            this.currentVersion = requireText(currentVersion, "currentVersion");
        }

        public Builder platform(String platform) {
            this.platform = requireText(platform, "platform");
            return this;
        }

        public Builder apiBaseUrl(String apiBaseUrl) {
            this.apiBaseUrl = requireText(apiBaseUrl, "apiBaseUrl");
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

        public HangarUpdateChecker build() {
            return new HangarUpdateChecker(this);
        }

        private static String requireText(String value, String field) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(field + " must not be blank.");
            }
            return value;
        }
    }
}
