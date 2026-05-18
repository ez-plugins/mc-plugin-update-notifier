package com.github.ezplugins.updater;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModrinthUpdateCheckerTest {
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void updateAvailableOn200Response() throws IOException {
        startServer(exchange -> {
            String json = "[{\"version_number\":\"1.3.0\",\"version_type\":\"release\",\"date_published\":\"2026-01-01T00:00:00Z\",\"files\":[{\"url\":\"https://cdn.modrinth.com/file.jar\"}]}]";
            sendJson(exchange, 200, json);
        });

        UpdateResult result = checker("1.2.0").checkNow();
        assertFalse(result.hasError());
        assertTrue(result.isUpdateAvailable());
        assertEquals("1.3.0", result.getLatestVersion().orElseThrow());
    }

    @Test
    void rateLimitedMappedToError() throws IOException {
        startServer(exchange -> {
            exchange.getResponseHeaders().add("X-Ratelimit-Remaining", "0");
            sendJson(exchange, 403, "{}");
        });

        UpdateResult result = checker("1.2.0").checkNow();
        assertTrue(result.hasError());
        assertEquals(UpdateCheckException.ErrorType.RATE_LIMITED, result.getError().orElseThrow().getErrorType());
    }

    @Test
    void tokenHeaderOptionalAndIncludedWhenProvided() throws IOException {
        startServer(exchange -> {
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            String json;
            if ("mrp_test".equals(auth)) {
                json = "[{\"version_number\":\"2.0.0\",\"version_type\":\"release\",\"date_published\":\"2026-01-01T00:00:00Z\",\"files\":[{\"url\":\"https://cdn.modrinth.com/file.jar\"}]}]";
            } else {
                json = "[{\"version_number\":\"1.0.0\",\"version_type\":\"release\",\"date_published\":\"2026-01-01T00:00:00Z\",\"files\":[{\"url\":\"https://cdn.modrinth.com/file.jar\"}]}]";
            }
            sendJson(exchange, 200, json);
        });

        UpdateResult noToken = checker("1.0.0").checkNow();
        UpdateResult withToken = checkerWithToken("1.0.0", "mrp_test").checkNow();
        assertFalse(noToken.isUpdateAvailable());
        assertTrue(withToken.isUpdateAvailable());
    }

    @Test
    void malformedResponseMappedToError() throws IOException {
        startServer(exchange -> sendJson(exchange, 200, "[{\"x\":true}]"));
        UpdateResult result = checker("1.0.0").checkNow();
        assertTrue(result.hasError());
        assertEquals(UpdateCheckException.ErrorType.INVALID_RESPONSE, result.getError().orElseThrow().getErrorType());
    }

    @Test
    void syncAndAsyncAreEquivalent() throws IOException, ExecutionException, InterruptedException {
        startServer(exchange -> {
            String json = "[{\"version_number\":\"1.4.0\",\"version_type\":\"release\",\"date_published\":\"2026-01-01T00:00:00Z\",\"files\":[{\"url\":\"https://cdn.modrinth.com/file.jar\"}]}]";
            sendJson(exchange, 200, json);
        });

        ModrinthUpdateChecker checker = checker("1.0.0");
        UpdateResult sync = checker.checkNow();
        UpdateResult async = checker.checkNowAsync().get();

        assertEquals(sync.isUpdateAvailable(), async.isUpdateAvailable());
        assertEquals(sync.getLatestVersion(), async.getLatestVersion());
        assertEquals(sync.hasError(), async.hasError());
    }

    private ModrinthUpdateChecker checker(String currentVersion) {
        return ModrinthUpdateChecker.builder("example-project", currentVersion)
                .apiBaseUrl("http://localhost:" + server.getAddress().getPort())
                .gameVersions(java.util.List.of("1.21.4"))
                .timeout(Duration.ofSeconds(2))
                .httpClient(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build())
                .build();
    }

    private ModrinthUpdateChecker checkerWithToken(String currentVersion, String token) {
        return ModrinthUpdateChecker.builder("example-project", currentVersion)
                .apiBaseUrl("http://localhost:" + server.getAddress().getPort())
                .gameVersions(java.util.List.of("1.21.4"))
                .authToken(token)
                .timeout(Duration.ofSeconds(2))
                .httpClient(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build())
                .build();
    }

    private interface Handler {
        void handle(com.sun.net.httpserver.HttpExchange exchange) throws IOException;
    }

    private void startServer(Handler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/project/example-project/version", exchange -> handler.handle(exchange));
        server.start();
    }

    private static void sendJson(com.sun.net.httpserver.HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes();
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        } finally {
            exchange.close();
        }
    }
}
