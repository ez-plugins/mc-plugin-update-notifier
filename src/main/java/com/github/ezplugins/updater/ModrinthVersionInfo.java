package com.github.ezplugins.updater;

import java.time.Instant;

final class ModrinthVersionInfo {
    private final String versionNumber;
    private final String versionType;
    private final String fileUrl;
    private final Instant publishedAt;

    ModrinthVersionInfo(String versionNumber, String versionType, String fileUrl, Instant publishedAt) {
        this.versionNumber = versionNumber;
        this.versionType = versionType;
        this.fileUrl = fileUrl;
        this.publishedAt = publishedAt;
    }

    String getVersionNumber() {
        return versionNumber;
    }

    String getVersionType() {
        return versionType;
    }

    String getFileUrl() {
        return fileUrl;
    }

    Instant getPublishedAt() {
        return publishedAt;
    }
}
