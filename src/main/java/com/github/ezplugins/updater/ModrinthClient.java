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
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ModrinthClient {
    private static final Pattern VERSION_NUMBER_PATTERN = Pattern.compile("\"version_number\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern VERSION_TYPE_PATTERN = Pattern.compile("\"version_type\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern DATE_PUBLISHED_PATTERN = Pattern.compile("\"date_published\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern FILE_URL_PATTERN = Pattern.compile("\"url\"\\s*:\\s*\"(https?://[^\"]+)\"");

    private final HttpClient httpClient;
    private final String apiBaseUrl;

    ModrinthClient(HttpClient httpClient, String apiBaseUrl) {
        this.httpClient = httpClient;
        this.apiBaseUrl = apiBaseUrl;
    }

    ModrinthVersionInfo fetchLatestVersion(
            String projectIdOrSlug,
            List<String> loaders,
            List<String> gameVersions,
            boolean includeChangelog,
            Optional<String> token,
            Duration timeout,
            String userAgent
    ) throws UpdateCheckException {
        String url = String.format(
                "%s/project/%s/version?include_changelog=%s",
                apiBaseUrl,
                urlEncode(projectIdOrSlug),
                includeChangelog
        );
        if (!loaders.isEmpty()) {
            url += "&loaders=" + urlEncode(asJsonArray(loaders));
        }
        if (!gameVersions.isEmpty()) {
            url += "&game_versions=" + urlEncode(asJsonArray(gameVersions));
        }

        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .timeout(timeout);

        token.ifPresent(value -> requestBuilder.header("Authorization", value));

        HttpResponse<String> response;
        try {
            response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (java.net.http.HttpTimeoutException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.TIMEOUT, "Modrinth API request timed out.", e);
        } catch (IOException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Modrinth API request failed.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "Modrinth API request interrupted.", e);
        }

        int statusCode = response.statusCode();
        if (statusCode == 404) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.NOT_FOUND, "Modrinth project or versions not found.");
        }
        if (statusCode == 401 || statusCode == 403) {
            if (response.headers().firstValue("X-Ratelimit-Remaining").map("0"::equals).orElse(false)) {
                throw new UpdateCheckException(UpdateCheckException.ErrorType.RATE_LIMITED, "Modrinth rate limit exceeded.");
            }
            throw new UpdateCheckException(UpdateCheckException.ErrorType.UNAUTHORIZED, "Unauthorized or forbidden by Modrinth.");
        }
        if (statusCode == 400) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.BAD_REQUEST, "Invalid Modrinth query parameters.");
        }
        if (statusCode < 200 || statusCode >= 300) {
            throw new UpdateCheckException(
                    UpdateCheckException.ErrorType.UNKNOWN_HTTP_ERROR,
                    "Unexpected HTTP status from Modrinth: " + statusCode
            );
        }

        return parseVersion(response.body());
    }

    private ModrinthVersionInfo parseVersion(String body) throws UpdateCheckException {
        int firstObjectStart = body.indexOf('{');
        if (firstObjectStart < 0) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.INVALID_RESPONSE, "No Modrinth versions in response.");
        }
        int firstObjectEnd = body.indexOf("},", firstObjectStart);
        if (firstObjectEnd < 0) {
            firstObjectEnd = body.lastIndexOf('}');
        }
        if (firstObjectEnd <= firstObjectStart) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.INVALID_RESPONSE, "Malformed Modrinth response.");
        }
        String firstItem = body.substring(firstObjectStart, firstObjectEnd + 1);

        String versionNumber = extractString(firstItem, VERSION_NUMBER_PATTERN);
        String versionType = extractString(firstItem, VERSION_TYPE_PATTERN);
        String datePublished = extractString(firstItem, DATE_PUBLISHED_PATTERN);
        String fileUrl = extractOptionalString(firstItem, FILE_URL_PATTERN).orElse(null);

        Instant publishedAt;
        try {
            publishedAt = Instant.parse(datePublished);
        } catch (DateTimeParseException e) {
            throw new UpdateCheckException(UpdateCheckException.ErrorType.INVALID_RESPONSE, "Invalid Modrinth date_published timestamp.", e);
        }

        return new ModrinthVersionInfo(versionNumber, versionType, fileUrl, publishedAt);
    }

    private String extractString(String body, Pattern pattern) throws UpdateCheckException {
        Matcher matcher = pattern.matcher(body);
        if (!matcher.find()) {
            throw new UpdateCheckException(
                    UpdateCheckException.ErrorType.INVALID_RESPONSE,
                    "Expected field missing in Modrinth response."
            );
        }
        return matcher.group(1);
    }

    private Optional<String> extractOptionalString(String body, Pattern pattern) {
        Matcher matcher = pattern.matcher(body);
        if (!matcher.find()) {
            return Optional.empty();
        }
        return Optional.of(matcher.group(1));
    }

    private static String asJsonArray(List<String> values) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                builder.append(",");
            }
            builder.append("\"").append(values.get(i)).append("\"");
        }
        builder.append("]");
        return builder.toString();
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
