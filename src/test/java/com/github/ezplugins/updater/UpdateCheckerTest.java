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

class UpdateCheckerTest {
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
            String json = "{\"tag_name\":\"v1.2.0\",\"html_url\":\"https://example/release\",\"published_at\":\"2025-01-01T00:00:00Z\"}";
            sendJson(exchange.getResponseBody(), exchange, 200, json);
        });

        UpdateChecker checker = checker("1.1.0");
        UpdateResult result = checker.checkNow();

        assertFalse(result.hasError());
        assertTrue(result.isUpdateAvailable());
        assertEquals("1.2.0", result.getLatestVersion().orElseThrow());
    }

    @Test
    void notFoundMappedToError() throws IOException {
        startServer(exchange -> sendJson(exchange.getResponseBody(), exchange, 404, "{}"));

        UpdateResult result = checker("1.0.0").checkNow();
        assertTrue(result.hasError());
        assertEquals(UpdateCheckException.ErrorType.NOT_FOUND, result.getError().orElseThrow().getErrorType());
    }

    @Test
    void unauthorizedMappedToError() throws IOException {
        startServer(exchange -> sendJson(exchange.getResponseBody(), exchange, 401, "{}"));

        UpdateResult result = checker("1.0.0").checkNow();
        assertTrue(result.hasError());
        assertEquals(UpdateCheckException.ErrorType.UNAUTHORIZED, result.getError().orElseThrow().getErrorType());
    }

    @Test
    void rateLimitMappedToError() throws IOException {
        startServer(exchange -> {
            exchange.getResponseHeaders().add("X-RateLimit-Remaining", "0");
            sendJson(exchange.getResponseBody(), exchange, 403, "{}");
        });

        UpdateResult result = checker("1.0.0").checkNow();
        assertTrue(result.hasError());
        assertEquals(UpdateCheckException.ErrorType.RATE_LIMITED, result.getError().orElseThrow().getErrorType());
    }

    @Test
    void malformedJsonMappedToError() throws IOException {
        startServer(exchange -> sendJson(exchange.getResponseBody(), exchange, 200, "{\"invalid\":true}"));

        UpdateResult result = checker("1.0.0").checkNow();
        assertTrue(result.hasError());
        assertEquals(UpdateCheckException.ErrorType.INVALID_RESPONSE, result.getError().orElseThrow().getErrorType());
    }

    @Test
    void tokenHeaderOptionalAndIncludedWhenProvided() throws IOException {
        startServer(exchange -> {
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            String json;
            if ("Bearer test-token".equals(auth)) {
                json = "{\"tag_name\":\"v2.0.0\",\"html_url\":\"https://example/release\",\"published_at\":\"2025-01-01T00:00:00Z\"}";
            } else {
                json = "{\"tag_name\":\"v1.0.0\",\"html_url\":\"https://example/release\",\"published_at\":\"2025-01-01T00:00:00Z\"}";
            }
            sendJson(exchange.getResponseBody(), exchange, 200, json);
        });

        UpdateResult noToken = checker("1.0.0").checkNow();
        UpdateResult withToken = checkerWithToken("1.0.0", "test-token").checkNow();

        assertFalse(noToken.isUpdateAvailable());
        assertTrue(withToken.isUpdateAvailable());
    }

    @Test
    void syncAndAsyncAreEquivalent() throws IOException, ExecutionException, InterruptedException {
        startServer(exchange -> {
            String json = "{\"tag_name\":\"v1.0.5\",\"html_url\":\"https://example/release\",\"published_at\":\"2025-01-01T00:00:00Z\"}";
            sendJson(exchange.getResponseBody(), exchange, 200, json);
        });

        UpdateChecker checker = checker("1.0.0");
        UpdateResult sync = checker.checkNow();
        UpdateResult async = checker.checkNowAsync().get();

        assertEquals(sync.isUpdateAvailable(), async.isUpdateAvailable());
        assertEquals(sync.getLatestVersion(), async.getLatestVersion());
        assertEquals(sync.hasError(), async.hasError());
    }

    private UpdateChecker checker(String currentVersion) {
        return UpdateChecker.builder("owner", "repo", currentVersion)
                .apiBaseUrl("http://localhost:" + server.getAddress().getPort())
                .timeout(Duration.ofSeconds(2))
                .httpClient(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build())
                .build();
    }

    private UpdateChecker checkerWithToken(String currentVersion, String token) {
        return UpdateChecker.builder("owner", "repo", currentVersion)
                .apiBaseUrl("http://localhost:" + server.getAddress().getPort())
                .githubToken(token)
                .timeout(Duration.ofSeconds(2))
                .httpClient(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build())
                .build();
    }

    private interface Handler {
        void handle(com.sun.net.httpserver.HttpExchange exchange) throws IOException;
    }

    private void startServer(Handler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/repos/owner/repo/releases/latest", exchange -> handler.handle(exchange));
        server.start();
    }

    private static void sendJson(OutputStream ignored, com.sun.net.httpserver.HttpExchange exchange, int status, String json) throws IOException {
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
