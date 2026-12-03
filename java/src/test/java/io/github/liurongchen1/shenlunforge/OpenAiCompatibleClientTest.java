package io.github.liurongchen1.shenlunforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Exercises the HTTP client against a local stub, not a live model. */
class OpenAiCompatibleClientTest {

    private HttpServer server;
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private String baseUrl;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = ("{\"choices\":[{\"message\":{\"role\":\"assistant\","
                    + "\"content\":\"compressed text\"}}]}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void returnsTheAssistantContent() throws Exception {
        OpenAiCompatibleClient client =
                new OpenAiCompatibleClient(baseUrl, "test-key", "test-model", Duration.ofSeconds(5));
        assertEquals("compressed text", client.complete("system", "user"));
    }

    @Test
    void sendsModelAndBothMessages() throws Exception {
        OpenAiCompatibleClient client =
                new OpenAiCompatibleClient(baseUrl, "test-key", "test-model", Duration.ofSeconds(5));
        client.complete("be terse", "summarise this");
        String body = lastBody.get();
        assertTrue(body.contains("\"model\":\"test-model\""), body);
        assertTrue(body.contains("\"role\":\"system\""), body);
        assertTrue(body.contains("be terse"), body);
        assertTrue(body.contains("summarise this"), body);
    }

    @Test
    void httpErrorsBecomeLlmExceptions() {
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(
                "http://127.0.0.1:1/v1", "k", "m", Duration.ofMillis(500));
        assertThrows(LlmClient.LlmException.class, () -> client.complete(null, "x"));
    }
}
