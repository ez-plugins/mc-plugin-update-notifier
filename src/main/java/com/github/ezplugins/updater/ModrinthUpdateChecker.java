package com.github.ezplugins.updater;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class ModrinthUpdateChecker implements UpdateSource {
    private static final String DEFAULT_API_BASE_URL = "https://api.modrinth.com/v2";
    private static final String DEFAULT_USER_AGENT = "ez-plugins/modrinth-update-checker/1.0";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(8);

    private final String projectIdOrSlug;
    private final String currentVersion;
    private final List<String> loaders;
    private final List<String> gameVersions;
    private final boolean includeChangelog;
    private final Optional<String> authToken;
    private final Duration timeout;
    private final String userAgent;
    private final ModrinthClient modrinthClient;

    private ModrinthUpdateChecker(Builder builder) {
        this.projectIdOrSlug = builder.projectIdOrSlug;
        this.currentVersion = builder.currentVersion;
        this.loaders = List.copyOf(builder.loaders);
        this.gameVersions = List.copyOf(builder.gameVersions);
        this.includeChangelog = builder.includeChangelog;
        this.authToken = Optional.ofNullable(builder.authToken).filter(s -> !s.isBlank());
        this.timeout = builder.timeout;
        this.userAgent = builder.userAgent;
        this.modrinthClient = builder.modrinthClient;
    }

    public static Builder builder(String projectIdOrSlug, String currentVersion) {
        return new Builder(projectIdOrSlug, currentVersion);
    }

    public UpdateResult checkNow() {
        try {
            ModrinthVersionInfo latest = modrinthClient.fetchLatestVersion(
                    projectIdOrSlug,
                    loaders,
                    gameVersions,
                    includeChangelog,
                    authToken,
                    timeout,
                    userAgent
            );
            String latestVersion = VersionComparator.normalize(latest.getVersionNumber());
            String normalizedCurrent = VersionComparator.normalize(currentVersion);
            boolean hasUpdate = VersionComparator.isNewer(normalizedCurrent, latestVersion);
            return UpdateResult.success(
                    hasUpdate,
                    currentVersion,
                    latestVersion,
                    latest.getVersionType(),
                    latest.getFileUrl(),
                    latest.getPublishedAt()
            );
        } catch (UpdateCheckException e) {
            return UpdateResult.failure(currentVersion, e);
        }
    }

    public CompletableFuture<UpdateResult> checkNowAsync() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                ModrinthVersionInfo latest = modrinthClient.fetchLatestVersion(
                        projectIdOrSlug,
                        loaders,
                        gameVersions,
                        includeChangelog,
                        authToken,
                        timeout,
                        userAgent
                );
                String latestVersion = VersionComparator.normalize(latest.getVersionNumber());
                String normalizedCurrent = VersionComparator.normalize(currentVersion);
                boolean hasUpdate = VersionComparator.isNewer(normalizedCurrent, latestVersion);
                return UpdateResult.success(
                        hasUpdate,
                        currentVersion,
                        latestVersion,
                        latest.getVersionType(),
                        latest.getFileUrl(),
                        latest.getPublishedAt()
                );
            } catch (UpdateCheckException e) {
                throw new CompletionException(e);
            }
        }).exceptionally(ex -> {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            if (cause instanceof UpdateCheckException) {
                return UpdateResult.failure(currentVersion, (UpdateCheckException) cause);
            }
            return UpdateResult.failure(
                    currentVersion,
                    new UpdateCheckException(
                            UpdateCheckException.ErrorType.NETWORK_ERROR,
                            "Unexpected async update check failure.",
                            cause
                    )
            );
        });
    }

    @Override
    public String getSourceName() {
        return "modrinth";
    }

    public static final class Builder {
        private final String projectIdOrSlug;
        private final String currentVersion;
        private final List<String> loaders = new ArrayList<>();
        private final List<String> gameVersions = new ArrayList<>();
        private boolean includeChangelog;
        private String authToken;
        private Duration timeout = DEFAULT_TIMEOUT;
        private String userAgent = DEFAULT_USER_AGENT;
        private String apiBaseUrl = DEFAULT_API_BASE_URL;
        private HttpClient httpClient = HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build();
        private ModrinthClient modrinthClient;

        private Builder(String projectIdOrSlug, String currentVersion) {
            this.projectIdOrSlug = requireText(projectIdOrSlug, "projectIdOrSlug");
            this.currentVersion = requireText(currentVersion, "currentVersion");
        }

        public Builder loaders(List<String> loaders) {
            this.loaders.clear();
            this.loaders.addAll(Objects.requireNonNull(loaders, "loaders"));
            return this;
        }

        public Builder gameVersions(List<String> gameVersions) {
            this.gameVersions.clear();
            this.gameVersions.addAll(Objects.requireNonNull(gameVersions, "gameVersions"));
            return this;
        }

        public Builder includeChangelog(boolean includeChangelog) {
            this.includeChangelog = includeChangelog;
            return this;
        }

        public Builder authToken(String authToken) {
            this.authToken = authToken;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        public Builder userAgent(String userAgent) {
            this.userAgent = requireText(userAgent, "userAgent");
            return this;
        }

        public Builder apiBaseUrl(String apiBaseUrl) {
            this.apiBaseUrl = requireText(apiBaseUrl, "apiBaseUrl");
            return this;
        }

        Builder httpClient(HttpClient httpClient) {
            this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
            return this;
        }

        public ModrinthUpdateChecker build() {
            if (loaders.isEmpty()) {
                loaders.add("paper");
            }
            if (modrinthClient == null) {
                modrinthClient = new ModrinthClient(httpClient, apiBaseUrl);
            }
            return new ModrinthUpdateChecker(this);
        }

        private static String requireText(String value, String field) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(field + " must not be blank.");
            }
            return value;
        }
    }
}
