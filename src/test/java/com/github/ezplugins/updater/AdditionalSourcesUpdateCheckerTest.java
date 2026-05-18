package com.github.ezplugins.updater;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdditionalSourcesUpdateCheckerTest {
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void spigotLegacyParsesVersion() throws IOException {
        startServer(exchange -> send(exchange, 200, "1.5.0"));
        SpigotLegacyUpdateChecker checker = SpigotLegacyUpdateChecker.builder(12345, "1.4.0")
                .baseUrl("http://localhost:" + server.getAddress().getPort() + "/legacy/update.php")
                .httpClient(HttpClient.newHttpClient())
                .build();
        UpdateResult result = checker.checkNow();
        assertFalse(result.hasError());
        assertTrue(result.isUpdateAvailable());
    }

    @Test
    void mavenMetadataParsesLatest() throws IOException {
        startServer(exchange -> send(exchange, 200,
                "<metadata><versioning><latest>2.1.0</latest><release>2.1.0</release></versioning></metadata>"));
        MavenMetadataUpdateChecker checker = MavenMetadataUpdateChecker
                .builder("http://localhost:" + server.getAddress().getPort() + "/maven-metadata.xml", "2.0.0")
                .httpClient(HttpClient.newHttpClient())
                .build();
        UpdateResult result = checker.checkNow();
        assertFalse(result.hasError());
        assertEquals("2.1.0", result.getLatestVersion().orElseThrow());
    }

    @Test
    void curseForgeParsesDisplayName() throws IOException {
        startServer(exchange -> send(exchange, 200,
                "{\"data\":[{\"displayName\":\"3.0.0\"},{\"displayName\":\"2.9.0\"}]}"));
        CurseForgeUpdateChecker checker = CurseForgeUpdateChecker.builder(2222, "2.0.0")
                .apiBaseUrl("http://localhost:" + server.getAddress().getPort())
                .httpClient(HttpClient.newHttpClient())
                .build();
        UpdateResult result = checker.checkNow();
        assertFalse(result.hasError());
        assertTrue(result.isUpdateAvailable());
    }

    @Test
    void hangarParsesVersionName() throws IOException {
        startServer(exchange -> send(exchange, 200,
                "{\"result\":[{\"name\":\"1.9.0\",\"createdAt\":\"2026-01-01T00:00:00Z\"}]}"));
        HangarUpdateChecker checker = HangarUpdateChecker.builder("EZ", "CoolPlugin", "1.8.0")
                .apiBaseUrl("http://localhost:" + server.getAddress().getPort())
                .timeout(Duration.ofSeconds(2))
                .httpClient(HttpClient.newHttpClient())
                .build();
        UpdateResult result = checker.checkNow();
        assertFalse(result.hasError());
        assertEquals("1.9.0", result.getLatestVersion().orElseThrow());
    }

    private interface Handler {
        void handle(com.sun.net.httpserver.HttpExchange exchange) throws IOException;
    }

    private void startServer(Handler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/legacy/update.php", exchange -> handler.handle(exchange));
        server.createContext("/maven-metadata.xml", exchange -> handler.handle(exchange));
        server.createContext("/mods/2222/files", exchange -> handler.handle(exchange));
        server.createContext("/projects/EZ/CoolPlugin/versions", exchange -> handler.handle(exchange));
        server.start();
    }

    private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes();
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        } finally {
            exchange.close();
        }
    }
}
