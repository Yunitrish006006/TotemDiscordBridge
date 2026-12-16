package dev.totem.discord.transport;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscordTransportPrivacyTest {
    @Test
    void workerAddressCredentialsAndResponseStayOutOfLogs() throws Exception {
        String secret = "privacy-test-secret-sentinel";
        String addressMarker = "privacy-test-address-sentinel";
        String responseMarker = "privacy-test-response-sentinel";
        Path testRoot = Path.of("build", "privacy-test");
        Files.createDirectories(testRoot);
        Path config = Files.createTempDirectory(testRoot, "relay-");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] body = responseMarker.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        var logger = (org.apache.logging.log4j.core.Logger) LogManager.getLogger("TotemDiscordTransportService");
        Level previousLevel = logger.getLevel();
        List<String> messages = new CopyOnWriteArrayList<>();
        var appender = new AbstractAppender("privacy-test", null, null, false, null) {
            @Override public void append(LogEvent event) {
                messages.add(event.getMessage().getFormattedMessage());
                if (event.getThrown() != null) {
                    var trace = new java.io.StringWriter();
                    event.getThrown().printStackTrace(new java.io.PrintWriter(trace));
                    messages.add(trace.toString());
                }
            }
        };
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(Level.ALL);
        server.start();
        try {
            DiscordTransportService.init(config);
            DiscordTransportService.updateConfig(true,
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/" + addressMarker, secret);
            DiscordTransportService.sendServerStatusImmediately("test", true, 0, 1, "test", 20.0);
            String combined = String.join("\n", messages);
            assertTrue(combined.contains("HTTP 500"), "Expected a captured transport failure");
            assertFalse(combined.contains(secret));
            assertFalse(combined.contains(addressMarker));
            assertFalse(combined.contains(responseMarker));
        } finally {
            server.stop(0);
            logger.removeAppender(appender);
            logger.setLevel(previousLevel);
            appender.stop();
            Files.writeString(config.resolve("discord-bridge.json"),
                    "{\"enabled\":false,\"workerUrl\":\"\",\"apiKey\":\"\",\"channels\":[]}");
            DiscordTransportService.init(config);
        }
    }
}
