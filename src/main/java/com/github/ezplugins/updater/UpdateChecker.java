package com.github.ezplugins.updater;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class UpdateChecker implements UpdateSource {
    private static final String DEFAULT_API_BASE_URL = "https://api.github.com";
    private static final String DEFAULT_USER_AGENT = "ezplugins-github-update-checker";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(8);

    private final String owner;
    private final String repo;
    private final String currentVersion;
    private final Optional<String> githubToken;
    private final Duration timeout;
    private final String userAgent;
    private final GitHubReleaseClient releaseClient;

    private UpdateChecker(Builder builder) {
        this.owner = builder.owner;
        this.repo = builder.repo;
        this.currentVersion = builder.currentVersion;
        this.githubToken = Optional.ofNullable(builder.githubToken).filter(s -> !s.isBlank());
        this.timeout = builder.timeout;
        this.userAgent = builder.userAgent;
        this.releaseClient = builder.releaseClient;
    }

    public static Builder builder(String owner, String repo, String currentVersion) {
        return new Builder(owner, repo, currentVersion);
    }

    public UpdateResult checkNow() {
        try {
            GitHubReleaseInfo latest = releaseClient.fetchLatestRelease(owner, repo, githubToken, timeout, userAgent);
            String latestVersion = VersionComparator.normalize(latest.getTagName());
            String normalizedCurrent = VersionComparator.normalize(currentVersion);
            boolean hasUpdate = VersionComparator.isNewer(normalizedCurrent, latestVersion);
            return UpdateResult.success(
                    hasUpdate,
                    currentVersion,
                    latestVersion,
                    latest.getTagName(),
                    latest.getHtmlUrl(),
                    latest.getPublishedAt()
            );
        } catch (UpdateCheckException e) {
            return UpdateResult.failure(currentVersion, e);
        }
    }

    public CompletableFuture<UpdateResult> checkNowAsync() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                GitHubReleaseInfo latest = releaseClient.fetchLatestRelease(owner, repo, githubToken, timeout, userAgent);
                String latestVersion = VersionComparator.normalize(latest.getTagName());
                String normalizedCurrent = VersionComparator.normalize(currentVersion);
                boolean hasUpdate = VersionComparator.isNewer(normalizedCurrent, latestVersion);
                return UpdateResult.success(
                        hasUpdate,
                        currentVersion,
                        latestVersion,
                        latest.getTagName(),
                        latest.getHtmlUrl(),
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
        return "github";
    }

    public static final class Builder {
        private final String owner;
        private final String repo;
        private final String currentVersion;
        private String githubToken;
        private Duration timeout = DEFAULT_TIMEOUT;
        private String userAgent = DEFAULT_USER_AGENT;
        private String apiBaseUrl = DEFAULT_API_BASE_URL;
        private HttpClient httpClient = HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build();
        private GitHubReleaseClient releaseClient;

        private Builder(String owner, String repo, String currentVersion) {
            this.owner = requireText(owner, "owner");
            this.repo = requireText(repo, "repo");
            this.currentVersion = requireText(currentVersion, "currentVersion");
        }

        public Builder githubToken(String githubToken) {
            this.githubToken = githubToken;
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

        public UpdateChecker build() {
            if (releaseClient == null) {
                releaseClient = new GitHubReleaseClient(httpClient, apiBaseUrl);
            }
            return new UpdateChecker(this);
        }

        private static String requireText(String value, String field) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(field + " must not be blank.");
            }
            return value;
        }
    }
}
