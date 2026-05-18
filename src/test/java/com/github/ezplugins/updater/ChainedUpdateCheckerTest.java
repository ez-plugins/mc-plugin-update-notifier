package com.github.ezplugins.updater;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChainedUpdateCheckerTest {
    @Test
    void usesBackupWhenPrimaryFails() {
        UpdateSource primary = new FakeSource("github", UpdateResult.failure("1.0.0",
                new UpdateCheckException(UpdateCheckException.ErrorType.NETWORK_ERROR, "down")));
        UpdateSource backup = new FakeSource("modrinth", UpdateResult.success(true, "1.0.0", "1.1.0",
                "1.1.0", "https://example", Instant.now()));

        ChainedUpdateResult result = ChainedUpdateChecker.builder()
                .primary(primary)
                .backup(backup)
                .build()
                .checkNow();

        assertEquals("modrinth", result.getSourceUsed().orElseThrow());
        assertTrue(result.getResult().isUpdateAvailable());
        assertTrue(result.getFailuresBySource().containsKey("github"));
    }

    @Test
    void returnsFirstSuccessWithoutUsingBackup() {
        UpdateSource primary = new FakeSource("github", UpdateResult.success(false, "1.0.0", "1.0.0",
                "1.0.0", "https://example", Instant.now()));
        UpdateSource backup = new FakeSource("modrinth", UpdateResult.success(true, "1.0.0", "2.0.0",
                "2.0.0", "https://example", Instant.now()));

        ChainedUpdateResult result = ChainedUpdateChecker.builder()
                .primary(primary)
                .backup(backup)
                .build()
                .checkNow();

        assertEquals("github", result.getSourceUsed().orElseThrow());
        assertFalse(result.getResult().isUpdateAvailable());
    }

    @Test
    void asyncWorks() throws ExecutionException, InterruptedException {
        UpdateSource primary = new FakeSource("spigot", UpdateResult.success(true, "1.0.0", "1.1.0",
                "1.1.0", null, Instant.now()));
        ChainedUpdateResult result = ChainedUpdateChecker.builder()
                .primary(primary)
                .build()
                .checkNowAsync()
                .get();
        assertEquals("spigot", result.getSourceUsed().orElseThrow());
    }

    private static final class FakeSource implements UpdateSource {
        private final String name;
        private final UpdateResult result;

        private FakeSource(String name, UpdateResult result) {
            this.name = name;
            this.result = result;
        }

        @Override
        public String getSourceName() {
            return name;
        }

        @Override
        public UpdateResult checkNow() {
            return result;
        }

        @Override
        public CompletableFuture<UpdateResult> checkNowAsync() {
            return CompletableFuture.completedFuture(result);
        }
    }
}
